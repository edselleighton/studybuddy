package com.studyapp.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Characterization tests for {@link AnswerChecker}: they pin down what the
 * checker does today.
 */
class AnswerCheckerTest {

    private final AnswerChecker checker = new AnswerChecker();

    // ---- Correct behaviour that must be preserved ----

    @Test
    void identicalAnswerIsCorrect() {
        assertEquals("CORRECT", checker.check("Paris", "Paris"));
    }

    @Test
    void caseDifferenceIsIgnored() {
        assertEquals("CORRECT", checker.check("Paris", "paris"));
    }

    @Test
    void accentsAreIgnored() {
        assertEquals("CORRECT", checker.check("héllo", "hello"));
    }

    @Test
    void leadingStopwordIsIgnored() {
        assertEquals("CORRECT", checker.check("The mitochondria", "mitochondria"));
    }

    @Test
    void minorTypoIsAccepted() {
        assertEquals("CORRECT", checker.check("Paris", "Pariss"));
    }

    @Test
    void synonymIsAccepted() {
        assertEquals("CORRECT", checker.check("big", "large"));
        assertEquals("CORRECT", checker.check("car", "automobile"));
    }

    @Test
    void unrelatedAnswerIsIncorrect() {
        assertEquals("INCORRECT", checker.check("Paris", "London"));
        assertEquals("INCORRECT", checker.check("a", "b"));
        assertEquals("INCORRECT", checker.check("x", "y"));
    }

    @Test
    void antonymIsIncorrect() {
        assertEquals("INCORRECT", checker.check("hot", "cold"));
    }

    @Test
    void partialAnswerIsClose() {
        assertEquals("CLOSE", checker.check("photosynthesis", "photosynthesis converts light"));
    }

    @Test
    void emptyAnswerAgainstRealAnswerIsIncorrect() {
        assertEquals("INCORRECT", checker.check("abc", ""));
        assertEquals("INCORRECT", checker.check("", "abc"));
        assertEquals("INCORRECT", checker.check("  ", "abc"));
    }

    // ---- Details that change the meaning ----

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "!= | ==", "+ | -", "? | !", "C++ | C", "C++ | C#", "-5 | 5", "x > 5 | x < 5",
            "a + b | a * b", "mass * volume | mass / volume",
            "1945 | 1946", "100 | 1000", "3.05 | 3", "x = 3 - 5 | x = 3 + 5", "3.14 | 3.15", "World War 1 | World War 2",
            "Water boils at 100 degrees Celsius | Water boils at 90 degrees Celsius",
            "It is reversible | It is not reversible",
            "Reptiles do not regulate heat | Reptiles regulate heat",
            "and | or", "in | on",
            "10\u2076 | 106", "2\u2075 | 25", ".5 | 5", "2:1 | 1:2",
            "It won't dissolve in water | It will dissolve in water",
            "Light travels three hundred thousand km per second | Light travels three hundred million km per second",
            "O(n!) | O(n)", "5! | 5", "one | two", "nineteen forty five | 1946",
            "thirty years | forty years", "thirteen colonies | fourteen colonies",
            "Viruses cannot reproduce without a host | Viruses can reproduce without a host"})
    void contradictingDetailIsIncorrect(String expected, String actual) {
        assertEquals("INCORRECT", checker.check(expected, actual));
        assertEquals("INCORRECT", checker.check(actual, expected));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "World War I | World War II", "5 kg | 5 km",
            "It began in 1914 and ended in 1918 | It began in 1918 and ended in 1914",
            "The proton is +1 and the electron is -1 | The proton is -1 and the electron is +1",
            "one cat and two dogs | two cats and one dog", "1939-1945 | 1945-1939",
            "No, it does not | It does not",
            "The treaty was signed in Paris in 1783 | The treaty was signed in Paris"})
    void missingDetailIsAtMostClose(String expected, String actual) {
        assertEquals("CLOSE", checker.check(expected, actual));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "+ | +", "!= | \u2260", "and | AND", "C++ | c++", "-5 | \u22125",
            "1,000 | 1000", "+5 | 5", "50% | 50", "x = 5 | x is 5", "a+b | a + b",
            "7/4/1776 | 7-4-1776", "1939-1945 | 1939\u20131945", "<div> | div",
            "The ratio is 3 : 1 | The ratio is 3:1", "3 : 1 | 3:1", "x = - 5 | x = -5",
            "1 000 000 | 1000000", "3.0 | 3", "5 km | 5km", "5 km | five km", "5km | five km", "5 km | 5 Km", "The race is 5 km long | The race is five km long", "50% | 50 percent", "3.05 | 3.05",
            "Paris! | Paris", "It was 1945! | It was 1945", "*Paris* | Paris", "TCP/IP | TCP IP",
            "I don't know | i dont know", "It isn't reversible | It isnt reversible",
            "It won't dissolve in water | It wont dissolve in water",
            "The probability is .05 | The probability is 0.05", "x\u00b2 | x^2", "H\u2082O | H2O",
            "x<y and y>z | x < y and y > z", "2 | two", "two hydrogen atoms | 2 hydrogen atoms",
            "hola! | Hola", "World War II! | World War II", "two! | 2",
            "The roots of the equation are 2 and 3 | The roots of the equation are 3 and 2",
            "between one hundred and two hundred years | between 100 and 200 years",
            "between five hundred and one thousand | between 500 and 1000",
            "between one hundred and one hundred and fifty | between 100 and 150",
            "between a hundred and a thousand | between 100 and 1000",
            "one hundred and two hundred | 100 and 200", "two hundred thousand | 200000",
            "one hundred and five thousand | 105,000", "one million two hundred thousand and six | 1,200,006",
            "one to two | 1 to 2", "one of two | 1 of 2", "one or two | 1 or 2",
            "Each cell has one nucleus and two nucleoli | Each cell has 1 nucleus and 2 nucleoli",
            "nineteen forty five | 1945", "nineteen fourteen | 1914", "twenty twenty-one | 2021",
            "nineteen hundred | 1900", "three point five | 3.5", "one point five million | 1,500,000",
            "three point one four | 3.14", "a hundred | 100", "a thousand | 1000",
            "a hundred and five | 105", "half a million | half a million",
            "one | 1", "one hundred and five | 105", "twenty-one | 21", "1.5 million | 1,500,000",
            "300 million | three hundred million", "World War II | World War 2",
            "World War II | world war ii", "It is not reversible | it isn't reversible",
            "The mitochondria is the powerhouse of the cell | The mitochondrai is the powerhouse of the cell"})
    void harmlessDifferenceIsCorrect(String expected, String actual) {
        assertEquals("CORRECT", checker.check(expected, actual));
    }

    /** Reordered phrases and a pronoun-like "one" cost some similarity, but are no contradiction. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "3 cats and 2 dogs | 2 dogs and 3 cats", "20 October 1962 | October 20, 1962",
            "one of the planets | the planets", "one of the planets found in 1846 | a planet found in 1846"})
    void rewordedAnswerIsClose(String expected, String actual) {
        assertEquals("CLOSE", checker.check(expected, actual));
    }

    @Test
    void missingAnswerIsNeverCorrect() {
        assertEquals("INCORRECT", checker.check("", ""));
        assertEquals("INCORRECT", checker.check(null, null));
        assertEquals("INCORRECT", checker.check("a", null));
    }
}
