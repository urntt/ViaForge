/*
 * This file is part of ViaForge - https://github.com/ViaVersion/ViaForge
 * Copyright (C) 2021-2026 Florian Reuth <git@florianreuth.de> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.viaversion.viaforge.java8;

import java.security.InvalidKeyException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.spec.InvalidKeySpecException;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class X25519KeysTest {

    private static final HexFormat HEX = HexFormat.of();
    private static final String X509_PREFIX = "302a300506032b656e032100";

    /**
     * The test vectors of RFC 7748, section 5.2.
     */
    @ParameterizedTest
    @CsvSource({
        "a546e36bf0527c9d3b16154b82465edd62144c0ac1fc5a18506a2244ba449ac4,"
            + "e6db6867583030db3594c1a424b15f7c726624ec26b3353b10a903a6d0ab1c4c,"
            + "c3da55379de9c6908e94ea4df28d084f32eccf03491c71f754b4075577a28552",
        "4b66e9d4d1b4673c5ad22691957d6af5c11b6421e0ea01d42ca4169e7918ba0d,"
            + "e5210f12786811d3f4b7959d0538ae2c31dbe7106fc03c3efc4cd549c715a493,"
            + "95cbde9476e8907d7aade45cb4b873f88b595a68799fa152e6f8f7647aac7957"
    })
    void calculatesTheTestVectors(final String scalar, final String coordinate, final String result) throws Exception {
        assertEquals(result, HEX.formatHex(X25519Keys.agree(keyPair(scalar).getPrivate(), publicKey(coordinate))));
    }

    /**
     * The key agreement of RFC 7748, section 6.1.
     */
    @Test
    void agreesOnTheSpecifiedSecret() throws Exception {
        final KeyPair alice = keyPair("77076d0a7318a57d3c16c17251b26645df4c2f87ebc0992ab177fba51db92c2a");
        final KeyPair bob = keyPair("5dab087e624a8a4b79e17f8b83800ee66f3bb1292618b6fd1c2f8b27ff88e0eb");
        assertEquals(X509_PREFIX + "8520f0098930a754748b7ddcb43ef75a0dbf3a0d26381af4eba4a98eaa9b4e6a", HEX.formatHex(alice.getPublic().getEncoded()));
        assertEquals(X509_PREFIX + "de9edb7d7b7dc1b4d35b61c2ece435373f8343c85b78674dadfc7e146f882b4f", HEX.formatHex(bob.getPublic().getEncoded()));

        final String secret = "4a5d9d5ba4ce2de1728e3bf480350f25e07e21c947d19e3376f09b3c1e161742";
        assertEquals(secret, HEX.formatHex(X25519Keys.agree(alice.getPrivate(), bob.getPublic())));
        assertEquals(secret, HEX.formatHex(X25519Keys.agree(bob.getPrivate(), alice.getPublic())));
    }

    @Test
    void decodesTheKeysOfJava() throws Exception {
        final PublicKey key = KeyPairGenerator.getInstance("X25519").generateKeyPair().getPublic();
        assertEquals(HEX.formatHex(key.getEncoded()), HEX.formatHex(X25519Keys.decodePublicKey(key.getEncoded()).getEncoded()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"X448", "Ed25519", "RSA"})
    void rejectsOtherKeys(final String algorithm) throws Exception {
        final PublicKey key = KeyPairGenerator.getInstance(algorithm).generateKeyPair().getPublic();
        assertThrows(InvalidKeySpecException.class, () -> X25519Keys.decodePublicKey(key.getEncoded()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", X509_PREFIX, X509_PREFIX + "00", X509_PREFIX + "0000000000000000000000000000000000000000000000000000000000000000" + "00"})
    void rejectsMalformedKeys(final String encoded) {
        assertThrows(InvalidKeySpecException.class, () -> X25519Keys.decodePublicKey(HEX.parseHex(encoded)));
    }

    /**
     * These would make the secret zero, whatever the own key is.
     */
    @ParameterizedTest
    @ValueSource(strings = {
        "0000000000000000000000000000000000000000000000000000000000000000",
        "0100000000000000000000000000000000000000000000000000000000000000"
    })
    void rejectsKeysOfSmallOrder(final String coordinate) throws Exception {
        final KeyPair own = keyPair("77076d0a7318a57d3c16c17251b26645df4c2f87ebc0992ab177fba51db92c2a");
        final PublicKey peer = publicKey(coordinate);
        assertThrows(InvalidKeyException.class, () -> X25519Keys.agree(own.getPrivate(), peer));
    }

    private static KeyPair keyPair(final String privateKey) {
        return X25519Keys.createKeyPair(HEX.parseHex(privateKey));
    }

    private static PublicKey publicKey(final String coordinate) throws InvalidKeySpecException {
        return X25519Keys.decodePublicKey(HEX.parseHex(X509_PREFIX + coordinate));
    }

}
