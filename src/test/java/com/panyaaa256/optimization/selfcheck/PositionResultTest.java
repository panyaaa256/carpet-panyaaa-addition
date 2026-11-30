package com.panyaaa256.optimization.selfcheck;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PositionResultTest {

    private static PositionResult result(int air, int count, long... solid) {
        return new PositionResult(solid, air, count);
    }

    @Test
    void identicalResultsMatch() {
        assertEquals(Mismatch.MATCH, PositionResult.compare(result(2, 5, 1, 2, 3), result(2, 5, 1, 2, 3)));
    }

    @Test
    void differentPositionsAreASetMismatch() {
        assertEquals(Mismatch.SET, PositionResult.compare(result(0, 3, 1, 2, 3), result(0, 3, 1, 2, 4)));
        assertEquals(Mismatch.SET, PositionResult.compare(result(0, 3, 1, 2, 3), result(0, 2, 1, 2)));
    }

    @Test
    void samePositionsInAnotherOrderAreAnOrderMismatch() {
        assertEquals(Mismatch.ORDER, PositionResult.compare(result(0, 3, 1, 2, 3), result(0, 3, 3, 1, 2)));
    }

    @Test
    void setIsCheckedBeforeAirAndCount() {
        assertEquals(Mismatch.SET, PositionResult.compare(result(0, 2, 1, 2), result(5, 9, 1, 3)));
        assertEquals(Mismatch.ORDER, PositionResult.compare(result(0, 2, 1, 2), result(5, 9, 2, 1)));
    }

    @Test
    void onlyAirDifferingIsAnAirMismatch() {
        assertEquals(Mismatch.AIR, PositionResult.compare(result(0, 3, 1, 2, 3), result(4, 7, 1, 2, 3)));
    }

    @Test
    void onlyCountDifferingIsACountMismatch() {
        assertEquals(Mismatch.COUNT, PositionResult.compare(result(1, 4, 1, 2, 3), result(1, 3, 1, 2, 3)));
    }

    @Test
    void unknownCountIsNotCompared() {
        assertEquals(Mismatch.MATCH, PositionResult.compare(result(1, PositionResult.UNKNOWN_COUNT, 1), result(1, 2, 1)));
    }
}
