package com.studyapp.controller;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The parts of an answer where a small difference changes the meaning:
 * numbers, operators and negation. {@link AnswerChecker} compares these
 * strictly, because the similarity score treats them like typos.
 */
record CriticalDetails(List<String> numbers, List<String> symbols, Set<String> negations,
                       String plainText, Set<String> wordsWithoutNegation, String template) {

    enum Match {
        /** Nothing important differs. */
        SAME,
        /** A detail is missing or extra, so the answer is at most close. */
        PARTIAL,
        /** A detail contradicts the expected answer. */
        CONFLICT
    }

    private static final Pattern SPACED_THOUSANDS =
            Pattern.compile("(?<![\\d.,])\\d{1,3}(?:(?: \\d{3}){2,}|(?: 000)+)(?![\\d,])");
    private static final Pattern THOUSANDS =
            Pattern.compile("(?<![\\d.,])\\d{1,3}(?:,\\d{3})+(?![\\d,])");
    // A minus is a sign only when nothing it could subtract from, or range from, touches it.
    private static final Pattern NUMBER =
            Pattern.compile("(?:(?<![\\p{L}\\d)\\]])-)?\\d+(?:\\.\\d+)?");
    private static final Pattern TAG = Pattern.compile("</?(\\p{L}[\\p{L}\\d]*)\\s*/?>");
    private static final Pattern ARROW = Pattern.compile("-{1,3}>");
    // Slashes, hyphens and carets are left out: they are mostly formatting (dates, and/or, x^2).
    // A "!" is a factorial after a small number or a one-letter variable ("5!", "n!"), but not in "It was 1945!".
    private static final Pattern SYMBOL = Pattern.compile(
            "\\d+ ?: ?\\d+|[<>=!]=+|[<>]+|=>?|(?<=\\p{L})#|&&|\\|\\||\\++|\\*+|(?<![\\p{L}\\d!])!(?=[\\p{L}(])"
                    + "|(?<=(?<![\\d.,])\\d{1,2}|(?<![\\p{L}\\d'])[\\p{L}&&[^I]])!(?!!)");
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\d]+(?:'\\p{L}+)?");
    private static final Pattern NOT_ALNUM = Pattern.compile("[^\\p{L}\\d]+");

    private static final Map<String, Integer> SMALL_NUMBERS = Map.ofEntries(
            Map.entry("zero", 0), Map.entry("one", 1), Map.entry("two", 2), Map.entry("three", 3),
            Map.entry("four", 4), Map.entry("five", 5), Map.entry("six", 6), Map.entry("seven", 7),
            Map.entry("eight", 8), Map.entry("nine", 9), Map.entry("ten", 10), Map.entry("eleven", 11),
            Map.entry("twelve", 12), Map.entry("thirteen", 13), Map.entry("fourteen", 14),
            Map.entry("fifteen", 15), Map.entry("sixteen", 16), Map.entry("seventeen", 17),
            Map.entry("eighteen", 18), Map.entry("nineteen", 19), Map.entry("twenty", 20),
            Map.entry("thirty", 30), Map.entry("forty", 40), Map.entry("fifty", 50),
            Map.entry("sixty", 60), Map.entry("seventy", 70), Map.entry("eighty", 80),
            Map.entry("ninety", 90));
    private static final Map<String, Long> MAGNITUDES = Map.of(
            "hundred", 100L, "thousand", 1_000L, "million", 1_000_000L,
            "billion", 1_000_000_000L, "trillion", 1_000_000_000_000L);
    // Single letters (I, V, X) are left out: they are usually ordinary letters.
    private static final Map<String, String> ROMAN = Map.ofEntries(
            Map.entry("ii", "2"), Map.entry("iii", "3"), Map.entry("iv", "4"),
            Map.entry("vi", "6"), Map.entry("vii", "7"), Map.entry("viii", "8"),
            Map.entry("ix", "9"), Map.entry("xi", "11"), Map.entry("xii", "12"),
            Map.entry("xiii", "13"), Map.entry("xiv", "14"));

    private static final String MAGNITUDE = "(?:" + String.join("|", MAGNITUDES.keySet()) + ")\\b";
    private static final String NUMBER_WORD =
            "(?:(?:" + String.join("|", SMALL_NUMBERS.keySet()) + ")\\b|" + MAGNITUDE + ")";
    // "a hundred" is 100, but "half a million" is not a million.
    private static final String A = "(?<!\\bhalf |\\bquarter of )a (?=" + MAGNITUDE + ")";
    private static final String PHRASE_WORD = "(?:" + A + ")?" + NUMBER_WORD;
    private static final Pattern NUMBER_PHRASE = Pattern.compile(
            "(\\bbetween )?\\b(" + PHRASE_WORD + "(?:(?: and |[ -])" + PHRASE_WORD + ")*)", Pattern.CASE_INSENSITIVE);

    private static final String DIGIT_WORD = "(?:one|two|three|four|five|six|seven|eight|nine)\\b";
    private static final String TEEN = "(?:ten|eleven|twelve|(?:thir|four|fif|six|seven|eigh|nine)teen)\\b";
    private static final String TENS = "(?:twenty|thirty|forty|fifty|sixty|seventy|eighty|ninety)\\b";
    private static final String BELOW_100 =
            "(?:" + TENS + "(?:[ -]" + DIGIT_WORD + ")?|" + TEEN + "|" + DIGIT_WORD + "|zero\\b)";
    private static final String BELOW_1000 = "(?:(?:" + BELOW_100 + "[ -]|a )?hundred\\b(?:(?: and |[ -])"
            + BELOW_100 + "(?![ -]hundred\\b))?|" + BELOW_100 + ")";
    private static final String YEAR =
            "(?:" + TEEN + "|twenty\\b)[ -](?:" + TENS + "(?:[ -]" + DIGIT_WORD + ")?|" + TEEN + ")";
    // One step of a number: "two hundred thousand", "nineteen forty five" or "one hundred and five".
    private static final Pattern NUMBER_PART = Pattern.compile("(?:" + BELOW_1000 + "[ -]|a )?"
            + "(thousand|million|billion|trillion)\\b|" + YEAR + "|" + BELOW_1000);
    private static final Pattern DECIMALS = Pattern.compile("(?<=\\b" + NUMBER_WORD + ") point ((?:zero\\b|"
            + DIGIT_WORD + ")(?:[ -](?:zero\\b|" + DIGIT_WORD + "))*)", Pattern.CASE_INSENSITIVE);
    private static final Pattern ONE =
            Pattern.compile("\\bone\\b|(?<![\\d.])1(?!\\.?\\d)", Pattern.CASE_INSENSITIVE);
    // Numbers that are only listed or added can come in any order: "2 and 3", "2 + 3".
    private static final Pattern ANY_ORDER = Pattern.compile("[^#]*#(?:(?:[\\s,+*]|\\band\\b|\\bor\\b)+#)*[^#]*");
    private static final Pattern DIGITS_WITH_MAGNITUDE = Pattern.compile(
            "(\\d+(?:\\.\\d+)?) (" + String.join("|", MAGNITUDES.keySet()) + ")\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern ROMAN_NUMERAL = Pattern.compile(
            "\\b(?:" + String.join("|", ROMAN.keySet()) + ")\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern SUPERSCRIPT =
            Pattern.compile("[\u2070\u00b9\u00b2\u00b3\u2074-\u2079]+");

    private static final Set<String> NEGATIONS =
            Set.of("not", "never", "no", "cannot", "neither", "nor");
    private static final Set<String> AUXILIARIES = Set.of(
            "do", "does", "did", "can", "could", "will", "would", "should",
            "is", "are", "was", "were", "be", "has", "have", "a", "an", "the");

    /** Reads the details from text that went through {@link #normalize} and {@link #numbersAsDigits}. */
    static CriticalDetails of(String clean) {
        String lower = clean.toLowerCase(Locale.ROOT);

        List<String> numbers = new ArrayList<>();
        Matcher number = NUMBER.matcher(clean);
        while (number.find()) {
            numbers.add(new BigDecimal(number.group()).stripTrailingZeros().toPlainString());
        }

        Set<String> negations = new HashSet<>();
        Set<String> words = new HashSet<>();
        Matcher word = WORD.matcher(lower);
        while (word.find()) {
            String value = word.group();
            if (NEGATIONS.contains(value)) {
                negations.add("not");
            } else if (value.equals("without")) {
                negations.add(value);
            } else if (!AUXILIARIES.contains(value)) {
                words.add(value.length() > 3 && value.endsWith("s")
                        ? value.substring(0, value.length() - 1) : value);
            }
        }

        return new CriticalDetails(numbers, symbolsIn(clean), negations,
                NOT_ALNUM.matcher(lower).replaceAll(" ").trim(), words,
                NUMBER.matcher(lower).replaceAll("#"));
    }

    /** One spelling for look-alike characters and "not" contractions, and no thousands separators. */
    static String normalize(String text) {
        String clean = text
                .replace("\u2260", "!=").replace("\u2264", "<=").replace("\u2265", ">=")
                .replace('\u00d7', '*').replace('\u00f7', '/')
                .replace('\u2019', '\'')
                .replace('\u2212', '-').replace('\u2013', '-').replace('\u2014', '-');
        // A power is not a digit: 10⁶ is 10^6, not 106. (Subscripts stay digits: H₂O is H2O.)
        clean = SUPERSCRIPT.matcher(clean).replaceAll(match -> "^" + match.group());
        clean = Normalizer.normalize(clean, Normalizer.Form.NFKC);
        clean = clean.replaceAll("(?i)\\bcan'?t\\b", "cannot")
                .replaceAll("(?i)\\bwon'?t\\b", "will not")
                .replaceAll("(?i)\\b(do|does|did|is|are|was|were|has|have|had|could|would|should)n'?t\\b", "$1 not")
                .replaceAll("(?<![\\p{L}\\d.])\\.(?=\\d)", "0.");
        clean = SPACED_THOUSANDS.matcher(clean).replaceAll(match -> match.group().replace(" ", ""));
        clean = clean.replaceAll("(?<=\\d) ?: ?(?=\\d)", ":")          // 3 : 1
                .replaceAll("([=<>(] ?)- (?=\\d)", "$1-")               // x = - 5
                .replaceAll("(?i)(?<=\\d) ?(?:%|per ?cent\\b)", "%")    // 50 percent
                .replaceAll("(?<![\\d.])(\\d+)\\.0+(?![\\d.]*\\d)", "$1"); // 3.0
        return THOUSANDS.matcher(clean).replaceAll(match -> match.group().replace(",", ""));
    }

    /**
     * The same text with number words and Roman numerals as digits: "three hundred" is 300.
     * "one" is often not a number ("one of the planets"), so it becomes 1 only when the
     * other answer has a "one" or 1 for each of them.
     */
    static String numbersAsDigits(String normalized, String other) {
        String text = numbersAsDigits(normalized);
        boolean sameOnes = ONE.matcher(text).results().count()
                == ONE.matcher(numbersAsDigits(other)).results().count();
        return sameOnes ? ONE.matcher(text).replaceAll("1") : text;
    }

    private static String numbersAsDigits(String normalized) {
        if (normalized.trim().equalsIgnoreCase("one")) {
            return "1";
        }
        // The "!" of "World War II!" must not look like a factorial once II is 2.
        String text = normalized.replaceAll("(?<=\\p{L}{2})!(?!=)", "");
        text = DECIMALS.matcher(text).replaceAll(match -> "." + decimalDigits(match.group(1)));
        text = NUMBER_PHRASE.matcher(text).replaceAll(match -> match.group(1) == null
                ? phraseAsDigits(match.group(2)) : match.group(1) + rangeAsDigits(match.group(2)));
        text = text.replaceAll("(?i)\\bone(?=\\.\\d)", "1");
        text = DIGITS_WITH_MAGNITUDE.matcher(text).replaceAll(match -> new BigDecimal(match.group(1))
                .multiply(BigDecimal.valueOf(MAGNITUDES.get(match.group(2).toLowerCase(Locale.ROOT))))
                .stripTrailingZeros().toPlainString());
        return ROMAN_NUMERAL.matcher(text)
                .replaceAll(match -> ROMAN.get(match.group().toLowerCase(Locale.ROOT)));
    }

    private static String decimalDigits(String words) {
        StringBuilder digits = new StringBuilder();
        for (String word : words.toLowerCase(Locale.ROOT).split("[ -]")) {
            digits.append(SMALL_NUMBERS.get(word));
        }
        return digits.toString();
    }

    /** After "between", one "and" separates two numbers: "five hundred and one thousand" is 500 and 1000. */
    private static String rangeAsDigits(String phrase) {
        String[] parts = phrase.toLowerCase(Locale.ROOT).split(" and ");
        if (parts.length == 1) {
            return phraseAsDigits(phrase);
        }
        int second = 1;
        while (second < parts.length - 1 && MAGNITUDES.keySet().stream().noneMatch(parts[second]::contains)) {
            second++;
        }
        List<String> all = List.of(parts);
        return phraseAsDigits(String.join(" and ", all.subList(0, second))) + " and "
                + phraseAsDigits(String.join(" and ", all.subList(second, parts.length)));
    }

    private static String phraseAsDigits(String phrase) {
        String text = phrase.toLowerCase(Locale.ROOT);
        StringBuilder done = new StringBuilder();
        String current = "";
        long total = 0;
        long scale = 1;
        int end = 0;
        Matcher part = NUMBER_PART.matcher(text);
        while (part.find()) {
            long partScale = part.group(1) == null ? 1 : MAGNITUDES.get(part.group(1));
            if (partScale < scale) { // "two thousand" + "five"
                total += valueOf(part.group());
                current = String.valueOf(total);
            } else { // a new number: "two three"
                done.append(current).append(text, end, part.start());
                total = valueOf(part.group());
                // Left as words: "one of them", "300 million".
                current = part.group().equals("one") || MAGNITUDES.containsKey(part.group())
                        ? part.group() : String.valueOf(total);
            }
            scale = partScale;
            end = part.end();
        }
        return done.append(current).append(text.substring(end)).toString();
    }

    private static long valueOf(String part) {
        long value = 0;
        for (String word : part.split("[ -]")) {
            if (MAGNITUDES.containsKey(word)) {
                value = Math.max(value, 1) * MAGNITUDES.get(word);
            } else if (SMALL_NUMBERS.containsKey(word)) { // not "and" or "a"
                int small = SMALL_NUMBERS.get(word);
                boolean year = value >= 10 && value <= 20 && small >= 10; // "nineteen forty"
                value = (year ? value * 100 : value) + small;
            }
        }
        return value;
    }

    /** Compares what was typed with the expected answer. */
    Match compareTo(CriticalDetails actual) {
        Match numberMatch = compare(numbers, actual.numbers);
        // "began in 1914 and ended in 1918" with the years swapped.
        if (numberMatch == Match.SAME && !numbers.equals(actual.numbers)
                && templateWords().equals(actual.templateWords())
                && !ANY_ORDER.matcher(template).matches()) {
            numberMatch = Match.PARTIAL;
        }
        Match symbolMatch = compare(symbols, actual.symbols);

        // "x = 5" and "x is 5" say the same thing.
        if (symbolMatch == Match.PARTIAL
                && (symbols.isEmpty() || actual.symbols.isEmpty())
                && onlyEquals(symbols) && onlyEquals(actual.symbols)) {
            symbolMatch = Match.SAME;
        }
        // "C++" and "C": the symbol is the only difference, so it is the whole answer.
        if (symbolMatch == Match.PARTIAL && plainText.equals(actual.plainText)) {
            symbolMatch = Match.CONFLICT;
        }

        Match negationMatch = Match.SAME;
        if (!negations.equals(actual.negations)) {
            // "irreversible" and "not reversible" can agree, so only a bare "not" is a conflict.
            negationMatch = wordsWithoutNegation.equals(actual.wordsWithoutNegation)
                    ? Match.CONFLICT : Match.PARTIAL;
        }

        return worst(numberMatch, worst(symbolMatch, negationMatch));
    }

    /** The words in order, singular, with # for each number. */
    private String templateWords() {
        return template.replaceAll("[^\\p{L}#]+", " ").replaceAll("(?<=\\p{L}{2})s\\b", "").trim();
    }

    private static Match compare(List<String> expected, List<String> actual) {
        List<String> missing = new ArrayList<>(expected);
        List<String> extra = new ArrayList<>();
        for (String value : actual) {
            if (!missing.remove(value)) {
                extra.add(value);
            }
        }
        if (missing.isEmpty() && extra.isEmpty()) {
            return Match.SAME;
        }
        return missing.isEmpty() || extra.isEmpty() ? Match.PARTIAL : Match.CONFLICT;
    }

    private static Match worst(Match left, Match right) {
        return left.compareTo(right) >= 0 ? left : right;
    }

    private static boolean onlyEquals(List<String> symbols) {
        return symbols.stream().allMatch("="::equals);
    }

    private static List<String> symbolsIn(String clean) {
        String text = ARROW.matcher(TAG.matcher(clean).replaceAll("$1")).replaceAll(" ");
        List<String> symbols = new ArrayList<>();
        Matcher matcher = SYMBOL.matcher(text);
        while (matcher.find()) {
            String symbol = matcher.group();
            if (symbol.startsWith("*") && !isBetweenOperands(text, matcher.start(), matcher.end())) {
                continue; // a bullet or *emphasis*
            }
            if (symbol.equals("+") && isSign(text, matcher.start())) {
                continue; // "+5" is 5
            }
            symbols.add(symbol);
        }
        return symbols;
    }

    private static boolean isBetweenOperands(String text, int start, int end) {
        if (start == 0 || end == text.length()) {
            return false;
        }
        boolean spaceBefore = Character.isWhitespace(text.charAt(start - 1));
        boolean spaceAfter = Character.isWhitespace(text.charAt(end));
        return spaceBefore == spaceAfter;
    }

    private static boolean isSign(String text, int index) {
        boolean opens = index == 0 || Character.isWhitespace(text.charAt(index - 1))
                || text.charAt(index - 1) == '(';
        return opens && index + 1 < text.length() && Character.isDigit(text.charAt(index + 1));
    }
}
