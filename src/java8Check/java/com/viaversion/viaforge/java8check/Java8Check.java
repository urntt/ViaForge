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

package com.viaversion.viaforge.java8check;

import com.viaversion.viaforge.common.ViaForgeCommon;
import com.viaversion.viaforge.common.extended.ExtendedNetworkManager;
import com.viaversion.viaforge.common.platform.ViaForgePlatform;
import com.viaversion.viaforge.common.platform.ViaForgeProtocolBase;
import com.viaversion.viaversion.api.Via;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.GameProfile;
import com.viaversion.viaversion.api.protocol.Protocol;
import com.viaversion.viaversion.api.protocol.ProtocolManager;
import com.viaversion.viaversion.api.protocol.ProtocolPathEntry;
import com.viaversion.viaversion.api.protocol.version.ProtocolVersion;
import com.viaversion.viaversion.protocols.v26_3to26_4.crypto.SessionKeys26_4;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.File;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.SortedMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarFile;
import javax.crypto.Cipher;
import net.raphimc.vialegacy.protocol.release.r1_7_6_10tor1_8.provider.GameProfileFetcher;

/**
 * Checks that a finished mod jar works on Java 8, which the supported game versions run on.
 * <p>
 * The Via libraries are made for newer Java versions. The build converts them, but doesn't fail when they use something
 * it can't convert. So this has to run on Java 8 itself, with the game's libraries in the class path.
 */
public final class Java8Check {

    private Java8Check() {
    }

    /**
     * @param args the mod jar, the protocol version of the game and the newest server version that has to be supported
     */
    public static void main(final String[] args) throws Exception {
        final String javaVersion = System.getProperty("java.specification.version");
        check("1.8".equals(javaVersion), "This check has to run on Java 8, not on " + javaVersion);

        checkReferences(new File(args[0]));
        checkMixins(new File(args[0]));
        checkTranslation(Integer.parseInt(args[1]), args[2]);
        checkFirstConnection();
        checkKeyExchange();
        System.exit(0); // ViaVersion's threads would keep the process alive
    }

    private static void checkReferences(final File jar) throws Exception {
        final SortedMap<String, String> problems;
        try (JarFile jarFile = new JarFile(jar)) {
            problems = new LinkageCheck(Java8Check.class.getClassLoader()).check(jarFile);
        }
        for (final Map.Entry<String, String> problem : problems.entrySet()) {
            System.err.println("Missing: " + problem.getKey() + ", used by " + problem.getValue());
        }
        check(problems.isEmpty(), "The jar uses " + problems.size() + " classes, methods or fields that don't exist");
        System.out.println("Everything that " + jar.getName() + " refers to exists on Java 8");
    }

    /**
     * Without its reference map, the mod only works in a development environment.
     */
    private static void checkMixins(final File jar) throws Exception {
        try (JarFile jarFile = new JarFile(jar); Scanner config = new Scanner(jarFile.getInputStream(jarFile.getEntry("mixins.viaforge.json")), "UTF-8")) {
            check(config.findWithinHorizon("\"refmap\"\\s*:\\s*\"([^\"]+)\"", 0) != null, "The mixin config should name a reference map");
            final String referenceMap = config.match().group(1);
            check(jarFile.getEntry(referenceMap) != null, "The jar should contain " + referenceMap);
            System.out.println("The jar contains " + referenceMap);
        }
    }

    /**
     * Starts ViaVersion like the mod does and loads all protocols.
     */
    private static void checkTranslation(final int gameVersion, final String newestServerVersion) throws Exception {
        final File directory = Files.createTempDirectory("viaforge").toFile();
        ViaForgeCommon.init(new CheckPlatform(gameVersion, directory));

        final ProtocolManager protocols = Via.getManager().getProtocolManager();
        final List<CompletableFuture<Void>> loading = new ArrayList<>();
        for (final Protocol<?, ?, ?, ?> protocol : protocols.getProtocols()) {
            final CompletableFuture<Void> future = protocols.getMappingLoaderFuture(protocol.getClass());
            if (future != null) {
                loading.add(future);
            }
        }
        check(!loading.isEmpty(), "The protocols shouldn't have been loaded already");
        // Throws if one of them couldn't be loaded, which ViaVersion itself only logs
        CompletableFuture.allOf(loading.toArray(new CompletableFuture<?>[0])).get(2, TimeUnit.MINUTES);

        final ProtocolVersion client = ProtocolVersion.getProtocol(gameVersion);
        final ProtocolVersion newestServer = ProtocolVersion.getClosest(newestServerVersion);
        check(newestServer != null, "ViaVersion doesn't know " + newestServerVersion);
        int servers = 0;
        for (final ProtocolVersion server : ProtocolVersion.getProtocols()) {
            if (server.newerThan(client) && server.olderThanOrEqualTo(newestServer)) {
                final List<ProtocolPathEntry> path = protocols.getProtocolPath(client, server);
                check(path != null && !path.isEmpty(), "There is no translation from " + client + " to " + server);
                servers++;
            }
        }
        System.out.println("Loaded the data of " + loading.size() + " protocols, " + client.getName() + " can join " + servers + " newer versions up to " + newestServer.getName());
    }

    /**
     * Connects for the first time since the start, when nothing but ViaVersion's start has created any protocols.
     */
    private static void checkFirstConnection() {
        final ProtocolVersion server = ViaForgeCommon.getManager().getTargetVersion();
        final ExtendedNetworkManager networkManager = (ExtendedNetworkManager) Proxy.newProxyInstance(
            Java8Check.class.getClassLoader(), new Class<?>[]{ExtendedNetworkManager.class}, (proxy, method, arguments) -> {
                check(method.getName().equals("viaForge$getTrackedVersion"), "The connection shouldn't be asked for " + method.getName());
                return server;
            }
        );
        final EmbeddedChannel channel = new EmbeddedChannel(new ChannelInboundHandlerAdapter());
        channel.pipeline().addLast("decoder", new ChannelInboundHandlerAdapter()).addLast("encoder", new ChannelOutboundHandlerAdapter());
        ViaForgeCommon.getManager().inject(channel, networkManager);

        final UserConnection connection = channel.attr(ViaForgeCommon.VF_VIA_USER).get();
        final List<Protocol> protocols = connection.getProtocolInfo().getPipeline().pipes();
        check(!protocols.isEmpty(), "The connection should use the mod's protocol");
        for (final Protocol<?, ?, ?, ?> protocol : protocols) {
            connection.getItemHasher(protocol); // Throws if the connection has no room for the protocol's data
        }
        System.out.println("The first connection has room for the data of its protocols");
    }

    /**
     * Performs the login key exchange of 26.4 with itself.
     */
    private static void checkKeyExchange() throws GeneralSecurityException {
        final KeyPair server = SessionKeys26_4.createKeyPair();
        final KeyPair client = SessionKeys26_4.createKeyPair();
        final long salt = SessionKeys26_4.createSalt();
        final SessionKeys26_4 serverKeys = SessionKeys26_4.create(
            true, server, SessionKeys26_4.DEFAULT_SERVER_NAME, SessionKeys26_4.decodePublicKey(client.getPublic().getEncoded()), "Player", 778, salt, true
        );
        final SessionKeys26_4 clientKeys = SessionKeys26_4.create(
            false, client, "Player", SessionKeys26_4.decodePublicKey(server.getPublic().getEncoded()), SessionKeys26_4.DEFAULT_SERVER_NAME, 778, salt, true
        );
        check(Arrays.equals(serverKeys.integrityDigest(), clientKeys.integrityDigest()), "Both sides should have the same integrity digest");
        check(serverKeys.authenticationDigest().equals(clientKeys.authenticationDigest()), "Both sides should have the same authentication digest");

        final byte[] message = "message".getBytes(StandardCharsets.UTF_8);
        final byte[] encrypted = clientKeys.serverboundCipher(Cipher.ENCRYPT_MODE).update(message);
        check(!Arrays.equals(message, encrypted), "The message should be encrypted");
        check(Arrays.equals(message, serverKeys.serverboundCipher(Cipher.DECRYPT_MODE).update(encrypted)), "The server should be able to decrypt the message");
        System.out.println("The key exchange of 26.4 works");
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static final class CheckPlatform implements ViaForgePlatform {

        private final int gameVersion;
        private final File directory;

        private CheckPlatform(final int gameVersion, final File directory) {
            this.gameVersion = gameVersion;
            this.directory = directory;
        }

        @Override
        public int getGameVersion() {
            return gameVersion;
        }

        @Override
        public boolean isSingleplayer() {
            return false;
        }

        @Override
        public File getLeadingDirectory() {
            return directory;
        }

        @Override
        public void joinServer(final String serverId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public GameProfileFetcher getGameProfileFetcher() {
            return new GameProfileFetcher() {
                @Override
                public UUID loadMojangUuid(final String playerName) {
                    throw new UnsupportedOperationException();
                }

                @Override
                public GameProfile loadGameProfile(final UUID uuid) {
                    throw new UnsupportedOperationException();
                }
            };
        }

        @Override
        public String getDecodeHandlerName() {
            return "decoder";
        }

        @Override
        public ViaForgeProtocolBase<?, ?, ?, ?> getCustomProtocol() {
            try {
                // Each game version has its own, which nothing may create earlier than in the game
                return (ViaForgeProtocolBase<?, ?, ?, ?>) Class.forName("com.viaversion.viaforge.platform.ViaForgeProtocol").getField("INSTANCE").get(null);
            } catch (final ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        }

    }

}
