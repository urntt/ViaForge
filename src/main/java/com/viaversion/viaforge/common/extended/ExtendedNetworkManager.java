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

package com.viaversion.viaforge.common.extended;

import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaforge.common.protocoltranslator.provider.ViaForgeConnectionOptionsProvider;
import com.viaversion.viaforge.common.protocoltranslator.provider.ViaForgeEncryptionProvider;
import com.viaversion.viaforge.common.protocoltranslator.provider.ViaForgeKeyExchangeProvider;
import javax.crypto.Cipher;

public interface ExtendedNetworkManager {

    /**
     * API method to setup the decryption side of the pipeline.
     * This method is called by the {@link ViaForgeEncryptionProvider} class.
     */
    void viaForge$setupPreNettyDecryption();

    /**
     * Joins the server on Mojang's session servers. If that fails, the connection is closed with the same message as
     * for older servers. This method is called by the {@link ViaForgeKeyExchangeProvider} class for 26.4+ servers.
     *
     * @param serverId the server id the server asks the session servers for
     * @return whether the login can continue
     */
    boolean viaForge$authenticate(final String serverId);

    /**
     * Decrypts everything received from now on.
     * This method is called by the {@link ViaForgeConnectionOptionsProvider} class for 26.4+ servers, as are the three
     * methods below. The client itself only enables both directions at once.
     *
     * @param cipher the cipher to decrypt with
     */
    void viaForge$enableDecryption(final Cipher cipher);

    /**
     * Encrypts everything sent from now on.
     *
     * @param cipher the cipher to encrypt with
     */
    void viaForge$enableEncryption(final Cipher cipher);

    /**
     * Decompresses every packet received from now on.
     *
     * @param threshold the size from which on the server compresses packets
     */
    void viaForge$enableDecompression(final int threshold);

    /**
     * Compresses packets sent from now on.
     *
     * @param threshold the size from which on packets are compressed
     */
    void viaForge$enableCompression(final int threshold);

    /**
     * @return the target version of the connection
     */
    ProtocolVersion viaForge$getTrackedVersion();

    /**
     * Sets the target version of the connection.
     *
     * @param version the target version
     */
    void viaForge$setTrackedVersion(final ProtocolVersion version);

}
