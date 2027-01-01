// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import static java.util.Map.entry;

/** A small curated layer for continuations that need two preceding words. */
final class ContextPredictions {
    private static final Map<String, List<String>> RUSSIAN = Map.ofEntries(
            entry("я сейчас", List.of("буду", "занят", "дома")),
            entry("я уже", List.of("дома", "здесь", "еду")),
            entry("я буду", List.of("дома", "там", "позже")),
            entry("ты уже", List.of("дома", "здесь", "едешь")),
            entry("мы уже", List.of("дома", "едем", "готовы")),
            entry("через пару", List.of("минут", "часов", "дней")),
            entry("через несколько", List.of("минут", "часов", "дней")),
            entry("ещё не", List.of("знаю", "готов", "успел")),
            entry("я не", List.of("знаю", "могу", "понимаю")),
            entry("мы не", List.of("знаем", "можем", "успели")),
            entry("давай не", List.of("будем", "сейчас", "сегодня")),
            entry("я тебе", List.of("напишу", "позвоню", "скажу")),
            entry("можешь мне", List.of("помочь", "позвонить", "написать")),
            entry("напиши мне", List.of("позже", "завтра", "сейчас")),
            entry("большое спасибо", List.of("за", "вам", "тебе")),
            entry("спасибо большое", List.of("за", "вам", "тебе")),
            entry("удачного тебе", List.of("дня", "вечера")),
            entry("всё будет", List.of("хорошо", "нормально", "готово")),
            entry("все будут", List.of("дома", "там", "готовы")),
            entry("во сколько", List.of("начало", "встреча", "приедешь")),
            entry("как у", List.of("тебя", "вас", "него")),
            entry("что ты", List.of("делаешь", "думаешь", "хочешь")),
            entry("где ты", List.of("сейчас", "был", "будешь")),
            entry("как всё", List.of("прошло", "будет", "началось"))
    );

    private static final Map<String, List<String>> ENGLISH = Map.ofEntries(
            entry("thank you", List.of("for", "so", "very")),
            entry("thanks for", List.of("your", "the", "checking")),
            entry("how are", List.of("you", "things", "we")),
            entry("where are", List.of("you", "we", "they")),
            entry("i am", List.of("here", "sorry", "ready")),
            entry("we are", List.of("here", "ready", "going")),
            entry("on my", List.of("way", "phone", "own")),
            entry("on your", List.of("way", "phone", "own")),
            entry("let me", List.of("know", "check", "see")),
            entry("give me", List.of("a", "some", "the")),
            entry("see you", List.of("later", "soon", "tomorrow")),
            entry("talk to", List.of("you", "me", "them")),
            entry("please let", List.of("me", "us", "them")),
            entry("can you", List.of("send", "help", "call")),
            entry("could you", List.of("send", "please", "help")),
            entry("in a", List.of("minute", "few", "moment")),
            entry("just a", List.of("second", "minute", "moment")),
            entry("have a", List.of("good", "great", "nice")),
            entry("i will", List.of("be", "send", "check")),
            entry("we will", List.of("be", "see", "send")),
            entry("i don't", List.of("know", "think", "have")),
            entry("i can", List.of("help", "send", "see")),
            entry("all the", List.of("best", "time", "way"))
    );

    private ContextPredictions() {}

    static List<String> forContext(final Locale locale, final NgramContext context) {
        if (locale == null || context == null || context.isNthPrevWordBeginningOfSentence(1)
                || context.isNthPrevWordBeginningOfSentence(2)) return List.of();
        final CharSequence recent = context.getNthPrevWord(1);
        final CharSequence earlier = context.getNthPrevWord(2);
        if (earlier == null || recent == null || earlier.length() == 0 || recent.length() == 0) {
            return List.of();
        }
        final Map<String, List<String>> model;
        switch (locale.getLanguage()) {
            case "ru": model = RUSSIAN; break;
            case "en": model = ENGLISH; break;
            default: return List.of();
        }
        return model.getOrDefault((earlier + " " + recent).toLowerCase(locale), List.of());
    }
}
