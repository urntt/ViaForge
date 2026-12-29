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
import com.viaversion.viaversion.api.connection.StorableObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.protocols.v26_3to26_4.crypto.SessionKeys26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.provider.KeyExchangeProvider;

/**
 * Answers the encryption request of 26.4+ servers, which the client doesn't understand and therefore never sees.
 */
public class ViaForgeKeyExchangeProvider implements KeyExchangeProvider {

    @Override
    public void handleKeyExchange(final UserConnection connection, final KeyExchange keyExchange) {
        final ExtendedNetworkManager networkManager = connection.getChannel().attr(ViaForgeCommon.VF_NETWORK_MANAGER).get();
        // Waits for the session servers on the netty thread, just like the client does for older servers.
        if (keyExchange.shouldAuthenticate() && !networkManager.viaForge$authenticate(keyExchange.sessionKeys().authenticationDigest())) {
            return;
        }

        connection.put(new SessionKeysStorage(keyExchange.sessionKeys()));
        keyExchange.sendResponse();
    }

    /**
     * Holds the session keys until the server applies the encryption, see {@link ViaForgeConnectionOptionsProvider}.
     */
    public record SessionKeysStorage(SessionKeys26_4 sessionKeys) implements StorableObject {
    }

}
