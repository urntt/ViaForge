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
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.Arrays;
import org.bouncycastle.math.ec.rfc7748.X25519;

/**
 * X25519 keys and key agreement for Java 8, which doesn't have them itself. The calculations are Bouncy Castle's.
 * <p>
 * Only uses the methods of {@link X25519} that don't need its Ed25519 class, as the build leaves out everything of
 * Bouncy Castle that isn't needed here.
 */
public final class X25519Keys {

    /**
     * What comes before the 32 bytes of the key in the X.509 encoding of every X25519 public key, see RFC 8410.
     */
    private static final byte[] X509_PREFIX = {0x30, 0x2a, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x6e, 0x03, 0x21, 0x00};
    private static final byte[] BASE_POINT = new byte[X25519.POINT_SIZE];

    static {
        BASE_POINT[0] = 9;
    }

    private X25519Keys() {
    }

    public static KeyPair createKeyPair(final SecureRandom random) {
        final byte[] privateKey = new byte[X25519.SCALAR_SIZE];
        X25519.generatePrivateKey(random, privateKey);
        return createKeyPair(privateKey);
    }

    static KeyPair createKeyPair(final byte[] privateKey) {
        final byte[] publicKey = new byte[X25519.POINT_SIZE];
        X25519.scalarMult(privateKey, 0, BASE_POINT, 0, publicKey, 0);
        return new KeyPair(new X25519PublicKey(publicKey), new X25519PrivateKey(privateKey));
    }

    /**
     * Decodes an X.509 encoded X25519 public key.
     *
     * @param encoded the encoded key
     * @return the public key
     * @throws InvalidKeySpecException if the key is malformed or not an X25519 key
     */
    public static PublicKey decodePublicKey(final byte[] encoded) throws InvalidKeySpecException {
        if (encoded.length != X509_PREFIX.length + X25519.POINT_SIZE || !Arrays.equals(Arrays.copyOf(encoded, X509_PREFIX.length), X509_PREFIX)) {
            throw new InvalidKeySpecException("Not an X25519 key");
        }
        return new X25519PublicKey(Arrays.copyOfRange(encoded, X509_PREFIX.length, encoded.length));
    }

    /**
     * Calculates the secret that both sides share.
     *
     * @param ownKey  the own private key, created by this class
     * @param peerKey the public key of the other side, created by this class
     * @return the shared secret
     * @throws InvalidKeyException if the keys aren't from this class or the other side's key doesn't lead to a secret
     */
    public static byte[] agree(final PrivateKey ownKey, final PublicKey peerKey) throws InvalidKeyException {
        if (!(ownKey instanceof X25519PrivateKey) || !(peerKey instanceof X25519PublicKey)) {
            throw new InvalidKeyException("Not an X25519 key");
        }

        final byte[] secret = new byte[X25519.POINT_SIZE];
        if (!X25519.calculateAgreement(((X25519PrivateKey) ownKey).key, 0, ((X25519PublicKey) peerKey).key, 0, secret, 0)) {
            throw new InvalidKeyException("Point has small order");
        }
        return secret;
    }

    private static final class X25519PublicKey implements PublicKey {

        private static final long serialVersionUID = 1L;

        private final byte[] key;

        private X25519PublicKey(final byte[] key) {
            this.key = key;
        }

        @Override
        public String getAlgorithm() {
            return "X25519";
        }

        @Override
        public String getFormat() {
            return "X.509";
        }

        @Override
        public byte[] getEncoded() {
            final byte[] encoded = Arrays.copyOf(X509_PREFIX, X509_PREFIX.length + key.length);
            System.arraycopy(key, 0, encoded, X509_PREFIX.length, key.length);
            return encoded;
        }

        @Override
        public boolean equals(final Object o) {
            return o instanceof X25519PublicKey && Arrays.equals(key, ((X25519PublicKey) o).key);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(key);
        }

    }

    /**
     * Never leaves the client, so it has no encoding.
     */
    private static final class X25519PrivateKey implements PrivateKey {

        private static final long serialVersionUID = 1L;

        private final byte[] key;

        private X25519PrivateKey(final byte[] key) {
            this.key = key;
        }

        @Override
        public String getAlgorithm() {
            return "X25519";
        }

        @Override
        public String getFormat() {
            return null;
        }

        @Override
        public byte[] getEncoded() {
            return null;
        }

    }

}
