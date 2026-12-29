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

package com.viaversion.viaforge.mixin.impl.connect;

import com.mojang.authlib.exceptions.AuthenticationException;
import com.mojang.authlib.exceptions.AuthenticationUnavailableException;
import com.mojang.authlib.exceptions.InvalidCredentialsException;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.platform.ViaChannelInitializer;
import com.viaversion.viaversion.platform.ViaDecodeHandler;
import com.viaversion.viaversion.platform.ViaEncodeHandler;
import com.viaversion.viaforge.common.ViaForgeCommon;
import com.viaversion.viaforge.common.extended.ExtendedNetworkManager;
import com.viaversion.viaforge.common.platform.VersionTracker;
import io.netty.channel.Channel;
import java.net.InetAddress;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.NettyCompressionDecoder;
import net.minecraft.network.NettyCompressionEncoder;
import net.minecraft.network.NettyEncryptingDecoder;
import net.minecraft.network.NettyEncryptingEncoder;
import net.minecraft.network.NetworkManager;
import net.minecraft.util.CryptManager;
import net.minecraft.util.LazyLoadBase;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.raphimc.vialegacy.api.LegacyProtocolVersion;
import net.raphimc.vialegacy.netty.PreNettyLengthRemover;
import org.apache.logging.log4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(NetworkManager.class)
public abstract class MixinNetworkManager implements ExtendedNetworkManager {

    @Shadow
    @Final
    private static Logger LOGGER;

    @Shadow
    private Channel channel;

    @Shadow
    private boolean isEncrypted;
    @Unique
    private Cipher viaForge$decryptionCipher;

    @Unique
    private ProtocolVersion viaForge$targetVersion;

    @Shadow
    public abstract void closeChannel(ITextComponent message);

    @Inject(method = "setCompressionThreshold", at = @At("RETURN"))
    public void reorderPipeline(int p_setCompressionTreshold_1_, CallbackInfo ci) {
        ViaChannelInitializer.reorderPipeline(channel.pipeline(), "compress", "decompress");
    }

    @Inject(method = "enableEncryption", at = @At("HEAD"), cancellable = true)
    private void storeEncryptionCiphers(SecretKey key, CallbackInfo ci) {
        if (viaForge$targetVersion != null && viaForge$targetVersion.olderThanOrEqualTo(LegacyProtocolVersion.r1_6_4)) {
            // Minecraft's encryption code is bad for us, we need to reorder the pipeline
            ci.cancel();

            // Minecraft 1.6.4 supports tile encryption which means the server can only enable one side of the encryption
            // So we only enable the encryption side and later enable the decryption side if the 1.7 -> 1.6 protocol
            // tells us to do, therefore we need to store the cipher instance.
            this.viaForge$decryptionCipher = CryptManager.createNetCipherInstance(2, key);

            // Enabling the encryption side
            this.isEncrypted = true;
            this.channel.pipeline().addBefore(PreNettyLengthRemover.NAME, "encrypt", new NettyEncryptingEncoder(CryptManager.createNetCipherInstance(1, key)));
        }
    }

    @Inject(method = "createNetworkManagerAndConnect", at = @At(value = "INVOKE", target = "Lio/netty/bootstrap/Bootstrap;group(Lio/netty/channel/EventLoopGroup;)Lio/netty/bootstrap/AbstractBootstrap;", remap = false), locals = LocalCapture.CAPTURE_FAILHARD)
    private static void setTargetVersion(InetAddress address, int serverPort, boolean useNativeTransport, CallbackInfoReturnable<NetworkManager> cir, NetworkManager networkmanager, Class oclass, LazyLoadBase lazyloadbase) {
        final ExtendedNetworkManager mixinNetworkManager = (ExtendedNetworkManager) networkmanager;
        mixinNetworkManager.viaForge$setTrackedVersion(VersionTracker.getServerProtocolVersion(address));
    }

    @Override
    public void viaForge$setupPreNettyDecryption() {
        // Enabling the decryption side for 1.6.4 if the 1.7 -> 1.6 protocol tells us to do
        this.channel.pipeline().addBefore(PreNettyLengthRemover.NAME, "decrypt", new NettyEncryptingDecoder(this.viaForge$decryptionCipher));
    }

    @Override
    public boolean viaForge$authenticate(final String serverId) {
        // The same as in NetHandlerLoginClient#handleEncryptionRequest
        try {
            ViaForgeCommon.getManager().getPlatform().joinServer(serverId);
            return true;
        } catch (final AuthenticationException e) {
            final ServerData serverData = Minecraft.getMinecraft().getCurrentServerData();
            if (serverData != null && serverData.isOnLAN()) {
                LOGGER.warn("Couldn't connect to auth servers but will continue to join LAN");
                return true;
            }

            final Object reason;
            if (e instanceof AuthenticationUnavailableException) {
                reason = new TextComponentTranslation("disconnect.loginFailedInfo.serversUnavailable");
            } else if (e instanceof InvalidCredentialsException) {
                reason = new TextComponentTranslation("disconnect.loginFailedInfo.invalidSession");
            } else {
                reason = e.getMessage();
            }
            this.closeChannel(new TextComponentTranslation("disconnect.loginFailedInfo", reason));
            return false;
        } catch (final Throwable t) {
            throw new IllegalStateException("Failed to join the server on the session servers", t);
        }
    }

    @Override
    public void viaForge$enableDecryption(final Cipher cipher) {
        this.channel.pipeline().addBefore("splitter", "decrypt", new NettyEncryptingDecoder(cipher));
    }

    @Override
    public void viaForge$enableEncryption(final Cipher cipher) {
        this.channel.pipeline().addBefore("prepender", "encrypt", new NettyEncryptingEncoder(cipher));
        this.isEncrypted = true; // The player list only shows heads on encrypted connections
    }

    // Unlike setCompressionThreshold, these add their handler to where ViaVersion expects it right away, as they are
    // called while ViaVersion's own handlers are at work and must not be moved.

    @Override
    public void viaForge$enableDecompression(final int threshold) {
        this.channel.pipeline().addBefore(ViaDecodeHandler.NAME, "decompress", new NettyCompressionDecoder(threshold));
    }

    @Override
    public void viaForge$enableCompression(final int threshold) {
        this.channel.pipeline().addBefore(ViaEncodeHandler.NAME, "compress", new NettyCompressionEncoder(threshold));
    }

    @Override
    public ProtocolVersion viaForge$getTrackedVersion() {
        return viaForge$targetVersion;
    }

    @Override
    public void viaForge$setTrackedVersion(ProtocolVersion version) {
        viaForge$targetVersion = version;
    }

}
