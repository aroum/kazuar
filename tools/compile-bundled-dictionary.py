#!/usr/bin/env python3
"""Compile a combined wordlist to V202 on stdout using a pinned AOSP checkout.

Requires a clean LatinIME checkout at the revision below, a JDK, JUnit 4 and
JSR-305. Diagnostics go to stderr. Example:
  python3 tools/compile-bundled-dictionary.py --aosp /path/to/LatinIME \
    --junit /path/to/junit-4.13.2.jar --jsr305 /path/to/jsr305-3.0.2.jar \
    dictionaries/sample.combined > /tmp/sample.dict
"""
import argparse
import gzip
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

REVISION = 'ddc1ce174c934da578446a120df613f7a0f7f2d8'
DIRECTORIES = [
    'tools/dicttool/src',
    'tools/dicttool/compat',
    'tools/dicttool/tests',
    'java/src/com/android/inputmethod/latin/makedict',
    'tests/src/com/android/inputmethod/latin/makedict',
]
JAVA_FILES = [
    'java/src/com/android/inputmethod/annotations/UsedForTesting.java',
    'java/src/com/android/inputmethod/annotations/ExternallyReferenced.java',
    'java/src/com/android/inputmethod/event/Combiner.java',
    'java/src/com/android/inputmethod/event/Event.java',
    'java/src/com/android/inputmethod/latin/BinaryDictionary.java',
    'java/src/com/android/inputmethod/latin/DicTraverseSession.java',
    'java/src/com/android/inputmethod/latin/Dictionary.java',
    'java/src/com/android/inputmethod/latin/InputPointers.java',
    'java/src/com/android/inputmethod/latin/LastComposedWord.java',
    'java/src/com/android/inputmethod/latin/PrevWordsInfo.java',
    'java/src/com/android/inputmethod/latin/SuggestedWords.java',
    'java/src/com/android/inputmethod/latin/WordComposer.java',
    'java/src/com/android/inputmethod/latin/settings/NativeSuggestOptions.java',
    'java/src/com/android/inputmethod/latin/settings/SettingsValuesForSuggestion.java',
    'java/src/com/android/inputmethod/latin/utils/BinaryDictionaryUtils.java',
    'java/src/com/android/inputmethod/latin/utils/CombinedFormatUtils.java',
    'java/src/com/android/inputmethod/latin/utils/CoordinateUtils.java',
    'java/src/com/android/inputmethod/latin/utils/FileUtils.java',
    'java/src/com/android/inputmethod/latin/utils/JniUtils.java',
    'java/src/com/android/inputmethod/latin/utils/LocaleUtils.java',
    'java/src/com/android/inputmethod/latin/utils/ResizableIntArray.java',
    'java/src/com/android/inputmethod/latin/utils/StringUtils.java',
    'java/src/com/android/inputmethod/latin/Constants.java',
    'java-overridable/src/com/android/inputmethod/latin/define/DebugFlags.java',
    'tests/src/com/android/inputmethod/latin/utils/ByteArrayDictBuffer.java',
]
MAKEDICT = 'tests/src/com/android/inputmethod/latin/makedict/'
READER = 'tools/dicttool/src/com/android/inputmethod/latin/dicttool/CombinedInputOutput.java'


def replace_expected(source, original, replacement, count=1):
    if source.count(original) != count:
        raise ValueError(f'Unexpected AOSP source around {original!r}')
    return source.replace(original, replacement)


def adapt_v202(path, source):
    """Emit V202 without a code-point table and preserve its offensive flag."""
    if path == MAKEDICT + 'BinaryDictEncoderUtils.java':
        return replace_expected(
            source,
            'headerBuffer.write((byte) (0xFF & (version >> 8)));\n'
            '        headerBuffer.write((byte) (0xFF & version));',
            'final int outputVersion = version == FormatSpec.VERSION2 ? 202 : version;\n'
            '        headerBuffer.write((byte) (0xFF & (outputVersion >> 8)));\n'
            '        headerBuffer.write((byte) (0xFF & outputVersion));')
    if path == MAKEDICT + 'FusionDictionary.java':
        marker = '    public void addBlacklistEntry(final String word,'
        return replace_expected(source, marker, """
    public void addV202Word(final String word, final ProbabilityInfo probabilityInfo,
            final ArrayList<WeightedString> shortcutTargets, final boolean isNotAWord,
            final boolean isPossiblyOffensive) {
        // V202 assigns the former blacklist bit to the offensive-word property.
        add(getCodePoints(word), probabilityInfo, shortcutTargets, isNotAWord,
                isPossiblyOffensive);
    }

""" + marker)
    if path == READER:
        source = replace_expected(source, 'boolean isNotAWord = false;',
                                  'boolean isNotAWord = false;\n        boolean isPossiblyOffensive = false;')
        source = replace_expected(source, '                isNotAWord = false;',
                                  '                isNotAWord = false;\n                isPossiblyOffensive = false;')
        source = replace_expected(source, 'isNotAWord = "true".equals(params[1]);',
                                  'isNotAWord = "true".equals(params[1]);\n'
                                  '                    } else if ("possibly_offensive".equals(params[0])) {\n'
                                  '                        isPossiblyOffensive = "true".equals(params[1]);')
        source = replace_expected(source, 'dict.add(word, probabilityInfo, shortcuts.isEmpty() ? null : shortcuts,',
                                  'dict.addV202Word(word, probabilityInfo, shortcuts.isEmpty() ? null : shortcuts,', 2)
        return replace_expected(source, 'isNotAWord);', 'isNotAWord, isPossiblyOffensive);', 2)
    return source

def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--aosp', type=Path, required=True)
    parser.add_argument('--junit', type=Path, required=True)
    parser.add_argument('--jsr305', type=Path, required=True)
    parser.add_argument('input', type=Path)
    args = parser.parse_args()
    root = args.aosp.resolve()
    revision = subprocess.check_output(['git', '-C', str(root), 'rev-parse', 'HEAD'], text=True).strip()
    if revision != REVISION:
        raise ValueError(f'AOSP checkout must be at {REVISION}, got {revision}')
    if subprocess.check_output(['git', '-C', str(root), 'status', '--porcelain', '--untracked-files=all']):
        raise ValueError('AOSP checkout must be clean, including untracked files')
    jars = [args.junit.resolve(strict=True), args.jsr305.resolve(strict=True)]
    tracked = subprocess.check_output(['git', '-C', str(root), 'ls-files', '-z'], text=True).split('\0')
    sources = sorted(root / name for name in tracked if name.endswith('.java')
                     and any(name.startswith(directory + '/') for directory in DIRECTORIES))
    sources.extend(root / name for name in JAVA_FILES)
    with tempfile.TemporaryDirectory(prefix='kazuar-dicttool-') as tmp:
        tmp = Path(tmp)
        classes = tmp / 'classes'
        classes.mkdir()
        patched_sources = []
        for name in sources:
            relative = name.relative_to(root)
            if str(relative) in {READER, MAKEDICT + 'FusionDictionary.java',
                                 MAKEDICT + 'BinaryDictEncoderUtils.java'}:
                patched = tmp / relative
                patched.parent.mkdir(parents=True, exist_ok=True)
                patched.write_text(adapt_v202(str(relative), name.read_text(encoding='utf-8')),
                                   encoding='utf-8')
                name = patched
            patched_sources.append(name)
        classpath = os.pathsep.join(map(str, jars))
        subprocess.run(['javac', '-encoding', 'UTF-8', '-cp', classpath, '-d', str(classes),
                        *map(str, patched_sources)], check=True, stdout=sys.stderr)
        source = tmp / 'input.combined'
        opener = gzip.open if args.input.suffix == '.gz' else open
        with opener(args.input, 'rb') as src, source.open('wb') as dst:
            shutil.copyfileobj(src, dst)
        output = tmp / 'output.dict'
        subprocess.run(['java', '-Dfile.encoding=UTF-8', '-Duser.language=en', '-Duser.country=US',
                        '-cp', os.pathsep.join([str(classes), classpath]),
                        'com.android.inputmethod.latin.dicttool.Dicttool', 'makedict',
                        '-s', str(source), '-d', str(output), '-2'], check=True, stdout=sys.stderr)
        with output.open('rb') as result:
            if result.read(6) != bytes.fromhex('9bc13afe00ca'):
                raise ValueError('dicttool did not produce a V202 dictionary')
            result.seek(0)
            shutil.copyfileobj(result, sys.stdout.buffer)


if __name__ == '__main__':
    try:
        main()
    except (OSError, ValueError, subprocess.CalledProcessError) as error:
        print(f'error: {error}', file=sys.stderr)
        sys.exit(1)
