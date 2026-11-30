package com.cartas.backend.scryfall.dto;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class ScryfallLookupResultTest {

    @Test
    void legendaryCreatureIsCommanderEligible() {
        ScryfallLookupResult result = new ScryfallLookupResult(
                UUID.randomUUID(), "Legendary Creature - Dinosaur", "");

        assertTrue(result.isCommanderEligible());
    }

    @Test
    void nonLegendaryCreatureIsNotCommanderEligible() {
        ScryfallLookupResult result = new ScryfallLookupResult(
                UUID.randomUUID(), "Creature - Dinosaur", "");

        assertFalse(result.isCommanderEligible());
    }

    @Test
    void legendaryNonCreatureWithoutCommanderTextIsNotCommanderEligible() {
        ScryfallLookupResult result = new ScryfallLookupResult(
                UUID.randomUUID(), "Legendary Enchantment - Background", "");

        assertFalse(result.isCommanderEligible());
    }

    @Test
    void commanderTextMakesPlaneswalkerEligible() {
        ScryfallLookupResult result = new ScryfallLookupResult(
                UUID.randomUUID(), "Legendary Planeswalker - Tasha", "Tasha can be your commander.");

        assertTrue(result.isCommanderEligible());
    }

    @Test
    void legendaryNonCreatureWithoutCommanderTextIsNotEligible() {
        ScryfallLookupResult result = new ScryfallLookupResult(
                UUID.randomUUID(), "Legendary Planeswalker - Jace", "+2: Draw a card.");

        assertFalse(result.isCommanderEligible());
    }

    @Test
    void nullOracleTextDoesNotBreakLegendaryCreatureEligibility() {
        ScryfallLookupResult result = new ScryfallLookupResult(
                UUID.randomUUID(), "Legendary Creature - Dragon", null);

        assertTrue(result.isCommanderEligible());
    }

    @Test
    void nullTypeLineAndOracleTextAreNotCommanderEligible() {
        ScryfallLookupResult result = new ScryfallLookupResult(UUID.randomUUID(), null, null);

        assertFalse(result.isCommanderEligible());
    }

    @Test
    void basicLandIsRecognized() {
        ScryfallLookupResult result = new ScryfallLookupResult(
                UUID.randomUUID(), "Basic Land - Forest", "");

        assertTrue(result.isBasicLand());
    }

    @Test
    void basicSnowLandIsRecognized() {
        ScryfallLookupResult result = new ScryfallLookupResult(
                UUID.randomUUID(), "Basic Snow Land - Island", "");

        assertTrue(result.isBasicLand());
    }

    @Test
    void nonBasicLandIsNotRecognizedAsBasic() {
        ScryfallLookupResult result = new ScryfallLookupResult(
                UUID.randomUUID(), "Land - Forest", "");

        assertFalse(result.isBasicLand());
    }

    @Test
    void nullTypeLineIsNotRecognizedAsBasic() {
        ScryfallLookupResult result = new ScryfallLookupResult(UUID.randomUUID(), null, null);

        assertFalse(result.isBasicLand());
    }
}
