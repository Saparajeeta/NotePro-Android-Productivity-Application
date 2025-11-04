package com.simplemobiletools.notes.pro.helpers

import java.security.MessageDigest

class PinPatternHelper {

    /**
     * Hash a PIN or pattern string for secure storage
     * @param input The PIN (4 digits) or pattern (string of dots)
     * @return Hashed string
     */
    fun hashPinPattern(input: String): String {
        return if (input.isEmpty()) {
            ""
        } else {
            val bytes = input.toByteArray()
            val digest = MessageDigest.getInstance("SHA-256")
            val hash = digest.digest(bytes)
            hash.joinToString("") { "%02x".format(it) }
        }
    }

    /**
     * Verify a PIN or pattern against stored hash
     * @param input User entered PIN/pattern
     * @param storedHash The stored hashed value
     * @return true if matches
     */
    fun verifyPinPattern(input: String, storedHash: String): Boolean {
        if (storedHash.isEmpty()) {
            return false  // No protection set
        }
        val inputHash = hashPinPattern(input)
        return inputHash == storedHash
    }

    /**
     * Validate PIN format (must be 4 digits)
     */
    fun isValidPin(pin: String): Boolean {
        return pin.length == 4 && pin.all { it.isDigit() }
    }

    /**
     * Validate pattern format (at least 4 dots, format like "0,0,1,1,2,1,3,0")
     */
    fun isValidPattern(pattern: String): Boolean {
        if (pattern.isEmpty()) return false
        val parts = pattern.split(",")
        return parts.size >= 4  // Minimum 4 dots
    }

    /**
     * Check if protection is enabled
     */
    fun hasProtection(pin: String, pattern: String): Boolean {
        return pin.isNotEmpty() || pattern.isNotEmpty()
    }
}
