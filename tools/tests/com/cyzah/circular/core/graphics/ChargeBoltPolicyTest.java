package com.cyzah.circular.core.graphics;
public final class ChargeBoltPolicyTest {
    private ChargeBoltPolicyTest() {
    }

    public static void main(String[] args) {
        assertFalse(ChargeBoltPolicy.showBolt(false, true), "uncharged batteries hide the bolt");
        assertFalse(ChargeBoltPolicy.showBolt(true, false), "the disabled setting hides the bolt");
        assertTrue(ChargeBoltPolicy.showBolt(true, true), "charging and the enabled setting show the bolt");
        System.out.println("ChargeBoltPolicyTest passed");
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void assertFalse(boolean condition, String message) {
        if (condition) {
            throw new AssertionError(message);
        }
    }
}
