// SPDX-License-Identifier: GPL-3.0-only
#include <algorithm>
#include <codecvt>
#include <iostream>
#include <locale>
#include <string>
#include <vector>

#include "dictionary/interface/ngram_listener.h"
#include "dictionary/structure/dictionary_structure_with_buffer_policy_factory.h"
#include "dictionary/utils/file_utils.h"
#include "dictionary/utils/binary_dictionary_shortcut_iterator.h"

namespace {
std::vector<int> codePoints(const char *utf8) {
    std::wstring_convert<std::codecvt_utf8<char32_t>, char32_t> converter;
    const auto word = converter.from_bytes(utf8);
    return {word.begin(), word.end()};
}

class PredictionCollector : public latinime::NgramListener {
 public:
    PredictionCollector(const latinime::DictionaryStructureWithBufferPolicy &dictionary, int wordId)
            : mDictionary(dictionary), mWordId(wordId) {}

    void onVisitEntry(int, int targetId) override {
        if (targetId == NOT_A_WORD_ID) return;
        int target[MAX_WORD_LENGTH];
        const int length = mDictionary.getCodePointsAndReturnCodePointCount(
                targetId, MAX_WORD_LENGTH, target);
        if (length <= 0) return;
        const auto attributes = mDictionary.getWordAttributesInContext(
                latinime::WordIdArrayView(&mWordId, 1), targetId, nullptr);
        if (attributes.getProbability() == NOT_A_PROBABILITY) return;
        mPredictions.emplace_back(attributes.getProbability(), std::u32string(target, target + length));
    }

    void printTopThree() {
        std::sort(mPredictions.begin(), mPredictions.end(), [](const auto &left, const auto &right) {
            if (left.first != right.first) return left.first > right.first;
            if (left.second.size() != right.second.size()) return left.second.size() < right.second.size();
            return left.second < right.second;
        });
        std::wstring_convert<std::codecvt_utf8<char32_t>, char32_t> converter;
        std::vector<std::u32string> printed;
        for (const auto &entry : mPredictions) {
            if (std::find(printed.begin(), printed.end(), entry.second) != printed.end()) continue;
            std::cout << converter.to_bytes(entry.second) << '\n';
            printed.push_back(entry.second);
            if (printed.size() == 3) break;
        }
    }

 private:
    const latinime::DictionaryStructureWithBufferPolicy &mDictionary;
    const int mWordId;
    std::vector<std::pair<int, std::u32string>> mPredictions;
};

}

int main(int argc, const char *argv[]) {
    if (argc < 3 || argc > 5 || (argc == 5 && std::string(argv[3]) != "--shortcut")) {
        std::cerr << "Usage: dictionary-probe DICT WORD [NEXT_WORD | --predictions | --offensive | --shortcut TARGET]\n";
        return 2;
    }
    const int size = latinime::FileUtils::getFileSize(argv[1]);
    auto dictionary = latinime::DictionaryStructureWithBufferPolicyFactory
            ::newPolicyForExistingDictFile(argv[1], 0, size, false);
    if (!dictionary) {
        std::cerr << "Could not open dictionary: " << argv[1] << '\n';
        return 1;
    }
    const auto word = codePoints(argv[2]);
    const auto wordId = dictionary->getWordId(latinime::CodePointArrayView(word.data(), word.size()), false);
    if (wordId == NOT_A_WORD_ID) {
        std::cerr << "Word missing: " << argv[2] << '\n';
        return 1;
    }
    if (argc == 3) {
        const int probability = dictionary->getProbabilityOfWord(latinime::WordIdArrayView(), wordId);
        if (probability == NOT_A_PROBABILITY || dictionary->isCorrupted()) return 1;
        std::cout << probability << '\n';
        return 0;
    }
    if (std::string(argv[3]) == "--predictions") {
        PredictionCollector predictions(*dictionary, wordId);
        dictionary->iterateNgramEntries(latinime::WordIdArrayView(&wordId, 1), &predictions);
        if (dictionary->isCorrupted()) return 1;
        predictions.printTopThree();
        return 0;
    }
    if (std::string(argv[3]) == "--offensive") {
        const auto attributes = dictionary->getWordAttributesInContext(
                latinime::WordIdArrayView(), wordId, nullptr);
        return attributes.isPossiblyOffensive() && !dictionary->isCorrupted() ? 0 : 1;
    }
    if (argc == 5) {
        const auto expected = codePoints(argv[4]);
        auto shortcuts = dictionary->getShortcutIterator(wordId);
        while (shortcuts.hasNextShortcutTarget()) {
            int target[MAX_WORD_LENGTH];
            int length = 0;
            bool whitelist = false;
            shortcuts.nextShortcutTarget(MAX_WORD_LENGTH, target, &length, &whitelist);
            if (length == static_cast<int>(expected.size())
                    && std::equal(expected.begin(), expected.end(), target)) {
                std::cout << (whitelist ? "whitelist" : "shortcut") << '\n';
                return dictionary->isCorrupted() ? 1 : 0;
            }
        }
        std::cerr << "Shortcut missing: " << argv[2] << " -> " << argv[4] << '\n';
        return 1;
    }
    const auto next = codePoints(argv[3]);
    const auto nextId = dictionary->getWordId(latinime::CodePointArrayView(next.data(), next.size()), false);
    const int probability = nextId == NOT_A_WORD_ID ? NOT_A_PROBABILITY
            : dictionary->getProbabilityOfWord(latinime::WordIdArrayView(&wordId, 1), nextId);
    if (probability == NOT_A_PROBABILITY || dictionary->isCorrupted()) {
        std::cerr << "Bigram missing: " << argv[2] << " " << argv[3] << '\n';
        return 1;
    }
    std::cout << probability << '\n';
}
