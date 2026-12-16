package com.example.consistenthashing.service;

import java.nio.charset.StandardCharsets;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import net.openhft.hashing.LongHashFunction;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class HashFunctions {

    private static final LongHashFunction XXH64 = LongHashFunction.xx();

    public static long hash(String input) {
        return XXH64.hashBytes(input.getBytes(StandardCharsets.UTF_8));
    }
}
