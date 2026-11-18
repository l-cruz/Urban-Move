package com.urbanmove.lambda.relocation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RelocationProposerHandlerTest {

    @Test
    void fewResourcesAndHighDemandIsDeficit() {
        assertTrue(RelocationProposerHandler.isDeficit(2, 11));
    }

    @Test
    void boundariesAreStrict() {
        assertFalse(RelocationProposerHandler.isDeficit(3, 50));
        assertFalse(RelocationProposerHandler.isDeficit(0, 10));
    }
}
