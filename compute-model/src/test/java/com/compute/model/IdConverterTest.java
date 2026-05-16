package com.compute.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IdConverterTest {

    @Test
    void convertsPathToK8sName() {
        assertEquals("rates-swaps-pricer", IdConverter.toKubernetesName("/rates/swaps/pricer"));
    }
}
