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

package com.viaversion.viaforge.common.protocoltranslator.provider;

import com.viaversion.viaforge.common.ViaForgeCommon;
import com.viaversion.viaforge.common.extended.ExtendedNetworkManager;
import com.viaversion.viaforge.common.protocoltranslator.provider.ViaForgeKeyExchangeProvider.SessionKeysStorage;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.protocols.v26_3to26_4.provider.ConnectionOptionsProvider;
import java.security.GeneralSecurityException;
import javax.crypto.Cipher;

/**
 * Enables encryption and compression when a 26.4+ server applies them: first for received data, then, once the server
 * has been told so, for sent data.
 */
public class ViaForgeConnectionOptionsProvider implements ConnectionOptionsProvider {

    @Override
    public void applyInbound(final UserConnection connection, final byte options, final int compressionThreshold) {
        final ExtendedNetworkManager networkManager = networkManager(connection);
        if ((options & ENCRYPTION) != 0) {
            try {
                networkManager.viaForge$enableDecryption(sessionKeys(connection).sessionKeys().clientboundCipher(Cipher.DECRYPT_MODE));
            } catch (final GeneralSecurityException e) {
                throw new IllegalStateException("Failed to enable decryption", e);
            }
        }
        if ((options & COMPRESSION) != 0) {
            networkManager.viaForge$enableDecompression(checkThreshold(compressionThreshold));
        }
    }

    @Override
    public void applyOutbound(final UserConnection connection, final byte options, final int compressionThreshold) {
        final ExtendedNetworkManager networkManager = networkManager(connection);
        if ((options & ENCRYPTION) != 0) {
            try {
                networkManager.viaForge$enableEncryption(sessionKeys(connection).sessionKeys().serverboundCipher(Cipher.ENCRYPT_MODE));
            } catch (final GeneralSecurityException e) {
                throw new IllegalStateException("Failed to enable encryption", e);
            }
            connection.remove(SessionKeysStorage.class);
        }
        if ((options & COMPRESSION) != 0) {
            networkManager.viaForge$enableCompression(checkThreshold(compressionThreshold));
        }
    }

    private static ExtendedNetworkManager networkManager(final UserConnection connection) {
        return connection.getChannel().attr(ViaForgeCommon.VF_NETWORK_MANAGER).get();
    }

    private static SessionKeysStorage sessionKeys(final UserConnection connection) {
        final SessionKeysStorage storage = connection.get(SessionKeysStorage.class);
        if (storage == null) {
            throw new IllegalStateException("The server applied encryption without a key exchange");
        }
        return storage;
    }

    private static int checkThreshold(final int compressionThreshold) {
        if (compressionThreshold < 0) {
            throw new IllegalStateException("The server applied compression without a threshold");
        }
        return compressionThreshold;
    }

}
