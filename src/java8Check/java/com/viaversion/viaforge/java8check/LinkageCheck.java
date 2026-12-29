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

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Looks up what the classes of a jar refer to among the classes of the running Java version and of the class path. Java
 * itself only notices that something is missing when it is about to be used.
 */
final class LinkageCheck {

    /**
     * What has to exist: the classes of Java, of the game's libraries, of the Via libraries, whose versions have to fit
     * together, and of JvmDowngrader. Others are only there while the game runs.
     */
    private static final String[] CHECKED = {"java/", "javax/", "io/netty/", "com/google/common/", "com/viaversion/", "net/raphimc/"};
    /**
     * Classes that may refer to something that doesn't exist, because they are only used where it does.
     */
    private static final String[] GUARDED = {
        "com/viaversion/viaversion/codec/hash/JavaCRC32C", // FallbackCRC32C takes its place
    };
    /**
     * What may be missing, because it is never used.
     */
    private static final String[] UNUSED = {
        "com/viaversion/viaforge/libs/bouncycastle/math/ec/rfc8032/Ed25519", // See X25519Keys
        "com/viaversion/viaversion/libs/fastutil/", // ViaVersion only includes the parts it uses
    };
    /**
     * JvmDowngrader concatenates bytes and shorts with methods that don't exist in the string representation that it
     * generates for records. Those are only for debugging.
     */
    private static final String GENERATED_TO_STRING = "jvmdowngrader$toString$toString";

    private static final String DOWNGRADER = "xyz/wagyourtail/jvmdg/";

    private static final int CONSTANT_CLASS = 7;
    private static final int CONSTANT_FIELD = 9;
    private static final int CONSTANT_METHOD = 10;
    private static final int CONSTANT_INTERFACE_METHOD = 11;

    private final ClassLoader classLoader;
    private final Map<String, ClassInfo> classes = new HashMap<>();
    private final SortedMap<String, String> problems = new TreeMap<>();

    LinkageCheck(final ClassLoader classLoader) {
        this.classLoader = classLoader;
    }

    /**
     * @param jarFile the jar whose classes to check
     * @return what is missing, with one of the classes that refer to it
     */
    SortedMap<String, String> check(final JarFile jarFile) throws IOException {
        for (final JarEntry entry : Collections.list(jarFile.entries())) {
            final String name = entry.getName();
            // Java 8 ignores the classes for newer versions in META-INF, and the game ignores what it brings along itself.
            // JvmDowngrader's own classes refer to parts of it that the build only includes if the mod uses them.
            if (!name.endsWith(".class") || name.startsWith("META-INF/") || name.startsWith("com/google/common/") || name.contains(DOWNGRADER)
                || startsWithAny(name, GUARDED)) {
                continue;
            }
            try (InputStream input = jarFile.getInputStream(entry)) {
                check(new ClassReader(input));
            }
        }
        return problems;
    }

    private void check(final ClassReader reader) {
        final char[] buffer = new char[reader.getMaxStringLength()];
        for (int i = 1; i < reader.getItemCount(); i++) {
            final int offset = reader.getItem(i);
            if (offset == 0) {
                continue; // The second half of a long or double
            }

            final int tag = reader.readByte(offset - 1);
            if (tag == CONSTANT_CLASS) {
                find(reader.readUTF8(offset, buffer), reader);
            } else if (tag == CONSTANT_FIELD || tag == CONSTANT_METHOD || tag == CONSTANT_INTERFACE_METHOD) {
                final String owner = reader.readClass(offset, buffer);
                final int nameAndType = reader.getItem(reader.readUnsignedShort(offset + 2));
                final String name = reader.readUTF8(nameAndType, buffer);
                final String descriptor = reader.readUTF8(nameAndType + 2, buffer);
                checkMember(owner, name, descriptor, tag != CONSTANT_FIELD, reader);
            }
        }
    }

    private void checkMember(final String owner, final String name, final String descriptor, final boolean method, final ClassReader user) {
        if (owner.startsWith("[")) {
            return; // Arrays only have the methods of Object
        }
        final ClassInfo info = find(owner, user);
        if (info != null && info.has(name + (method ? "" : ":") + descriptor, method) == Presence.MISSING && !isGeneratedToString(owner, name, descriptor, user)) {
            problems.putIfAbsent(owner + "." + name + " " + descriptor, user.getClassName());
        }
    }

    /**
     * @return whether the class only uses the member in the string representation that JvmDowngrader generated for it
     */
    private static boolean isGeneratedToString(final String owner, final String name, final String descriptor, final ClassReader user) {
        final boolean[] usedElsewhere = new boolean[1];
        user.accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(final int access, final String method, final String methodDescriptor, final String signature, final String[] exceptions) {
                return GENERATED_TO_STRING.equals(method) ? null : new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitMethodInsn(final int opcode, final String usedOwner, final String usedName, final String usedDescriptor, final boolean isInterface) {
                        usedElsewhere[0] |= usedOwner.equals(owner) && usedName.equals(name) && usedDescriptor.equals(descriptor);
                    }
                };
            }
        }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return "java/lang/StringBuilder".equals(owner) && !usedElsewhere[0];
    }

    private ClassInfo find(final String name, final ClassReader user) {
        final String elementName = name.startsWith("[") ? elementName(name) : name;
        if (elementName == null) {
            return null; // An array of primitives
        }
        final ClassInfo info = load(elementName);
        if (info == null && (startsWithAny(elementName, CHECKED) || elementName.contains(DOWNGRADER)) && !startsWithAny(elementName, UNUSED)) {
            problems.putIfAbsent(elementName, user.getClassName());
        }
        return info;
    }

    private static String elementName(final String array) {
        final int element = array.lastIndexOf('[') + 1;
        return array.charAt(element) == 'L' ? array.substring(element + 1, array.length() - 1) : null;
    }

    private ClassInfo load(final String name) {
        if (classes.containsKey(name)) {
            return classes.get(name);
        }

        ClassInfo info = null;
        try (InputStream input = classLoader.getResourceAsStream(name + ".class")) {
            if (input != null) {
                info = new ClassInfo();
                new ClassReader(input).accept(info, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            }
        } catch (final IOException e) {
            throw new IllegalStateException("Failed to read " + name, e);
        }
        classes.put(name, info);
        return info;
    }

    private static boolean startsWithAny(final String name, final String[] prefixes) {
        for (final String prefix : prefixes) {
            if (name.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private enum Presence {
        PRESENT,
        MISSING,
        /**
         * A superclass isn't on the class path.
         */
        UNKNOWN
    }

    private final class ClassInfo extends ClassVisitor {

        private final Map<String, Boolean> members = new HashMap<>();
        private final List<String> parents = new ArrayList<>();

        private ClassInfo() {
            super(Opcodes.ASM9);
        }

        @Override
        public void visit(final int version, final int access, final String name, final String signature, final String superName, final String[] interfaces) {
            if (superName != null) {
                parents.add(superName);
            }
            Collections.addAll(parents, interfaces);
        }

        @Override
        public FieldVisitor visitField(final int access, final String name, final String descriptor, final String signature, final Object value) {
            members.put(name + ":" + descriptor, false);
            return null;
        }

        @Override
        public MethodVisitor visitMethod(final int access, final String name, final String descriptor, final String signature, final String[] exceptions) {
            // Methods like MethodHandle.invoke accept every descriptor
            final boolean polymorphic = (access & Opcodes.ACC_NATIVE) != 0 && (access & Opcodes.ACC_VARARGS) != 0;
            members.put(polymorphic ? name : name + descriptor, polymorphic);
            return null;
        }

        private Presence has(final String member, final boolean method) {
            if (members.containsKey(member) || method && members.getOrDefault(member.substring(0, member.indexOf('(')), false)) {
                return Presence.PRESENT;
            }

            Presence presence = Presence.MISSING;
            for (final String parent : parents) {
                final ClassInfo info = load(parent);
                final Presence inherited = info == null ? Presence.UNKNOWN : info.has(member, method);
                if (inherited == Presence.PRESENT) {
                    return Presence.PRESENT;
                } else if (inherited == Presence.UNKNOWN) {
                    presence = Presence.UNKNOWN;
                }
            }
            return presence;
        }

    }

}
