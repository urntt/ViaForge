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

import com.viaversion.viaversion.protocols.v26_3to26_4.crypto.SessionKeys26_4;
import java.security.KeyPair;
import java.util.Random;
import javax.crypto.Cipher;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

/**
 * Compares the session keys for Java 8 with ViaVersion's own, which act as the server here.
 */
class SessionKeys26_4Test {

    private final Random random = new Random();

    @Test
    void replacesTheOriginal() throws Exception {
        final Class<?> original = OriginalClasses.load(SessionKeys26_4.class);
        assertNotSame(original, SessionKeys26_4.class);
        assertEquals(OriginalClasses.publicMembers(original), OriginalClasses.publicMembers(SessionKeys26_4.class));
    }

    @RepeatedTest(50)
    void leadsToTheSameKeysAsTheOriginal() throws Exception {
        final String serverName = random.nextBoolean() ? SessionKeys26_4.DEFAULT_SERVER_NAME : "";
        final String playerName = "Player_" + random.nextInt(1000);
        final int protocolVersion = random.nextBoolean() ? 778 : 0x40000000 | random.nextInt(1000);
        final long salt = SessionKeys26_4.createSalt();
        final boolean authenticate = random.nextBoolean();

        final Original server = new Original();
        final KeyPair serverKeyPair = (KeyPair) server.callStatic("createKeyPair");
        final KeyPair clientKeyPair = SessionKeys26_4.createKeyPair();
        server.keys = server.callStatic("create", true, serverKeyPair, serverName, server.callStatic("decodePublicKey", (Object) clientKeyPair.getPublic().getEncoded()),
            playerName, protocolVersion, salt, authenticate);
        final SessionKeys26_4 client = SessionKeys26_4.create(false, clientKeyPair, playerName, SessionKeys26_4.decodePublicKey(serverKeyPair.getPublic().getEncoded()),
            serverName, protocolVersion, salt, authenticate);

        assertArrayEquals((byte[]) server.call("integrityDigest"), client.integrityDigest());
        assertEquals(server.call("authenticationDigest"), client.authenticationDigest());

        final byte[] data = new byte[1000];
        random.nextBytes(data);
        final Cipher serverDecryption = (Cipher) server.call("serverboundCipher", Cipher.DECRYPT_MODE);
        assertArrayEquals(data, serverDecryption.update(client.serverboundCipher(Cipher.ENCRYPT_MODE).update(data)));
        final Cipher serverEncryption = (Cipher) server.call("clientboundCipher", Cipher.ENCRYPT_MODE);
        assertArrayEquals(data, client.clientboundCipher(Cipher.DECRYPT_MODE).update(serverEncryption.update(data)));
    }

    private static final class Original {

        private final Class<?> clazz = OriginalClasses.load(SessionKeys26_4.class);
        private Object keys;

        private Original() throws ClassNotFoundException {
        }

        private Object callStatic(final String name, final Object... arguments) throws ReflectiveOperationException {
            return call(null, name, arguments);
        }

        private Object call(final String name, final Object... arguments) throws ReflectiveOperationException {
            return call(keys, name, arguments);
        }

        private Object call(final Object instance, final String name, final Object... arguments) throws ReflectiveOperationException {
            for (final var method : clazz.getMethods()) {
                if (method.getName().equals(name)) {
                    return method.invoke(instance, arguments);
                }
            }
            throw new NoSuchMethodException(name);
        }

    }

}
