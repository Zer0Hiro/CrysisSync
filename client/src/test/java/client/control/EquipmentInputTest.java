package client.control;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EquipmentInputTest {

    /**
     * Description: a station that is a whole number of 1 or more is accepted, with spaces around it ignored.
     * Input: "1", "2", "42", "2147483647", " 5 ", tab + "7" + newline.
     * Expected: isValidStation returns true for each one.
     */
    @ParameterizedTest
    @ValueSource(strings = {"1", "2", "42", "2147483647", " 5 ", "\t7\n"})
    void positiveWholeNumberIsValid(String station) {
        assertTrue(EquipmentInput.isValidStation(station));
    }

    /**
     * Description: a missing or blank station is not valid.
     * Input: null, "", " ", tab.
     * Expected: isValidStation returns false for each one.
     */
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void blankStationIsNotValid(String station) {
        assertFalse(EquipmentInput.isValidStation(station));
    }

    /**
     * Description: zero and negative numbers are not valid, because the database needs a station above 0.
     * Input: "0", "-1", "-42", "-2147483648".
     * Expected: isValidStation returns false for each one.
     */
    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "-42", "-2147483648"})
    void zeroOrNegativeStationIsNotValid(String station) {
        assertFalse(EquipmentInput.isValidStation(station));
    }

    /**
     * Description: text that is not a plain whole number, or is too big for a number, is not valid.
     * Input: "abc", "5a", "1.5", "1,5", "4 2", "1e3", "99999999999".
     * Expected: isValidStation returns false for each one.
     */
    @ParameterizedTest
    @ValueSource(strings = {"abc", "5a", "1.5", "1,5", "4 2", "1e3", "99999999999"})
    void nonNumericStationIsNotValid(String station) {
        assertFalse(EquipmentInput.isValidStation(station));
    }

    /**
     * Description: a valid station text is converted to a number with the spaces removed.
     * Input: parseStation("12"), parseStation(" 3 ").
     * Expected: 12 and 3.
     */
    @Test
    void parseStationConvertsAndTrims() {
        assertEquals(12, EquipmentInput.parseStation("12"));
        assertEquals(3, EquipmentInput.parseStation(" 3 "));
    }
}
