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

import java.io.File;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * Loads the classes of ViaVersion that this project replaces, next to the replacements that the tests otherwise see.
 */
final class OriginalClasses {

    private static final ClassLoader LOADER = createLoader();

    private OriginalClasses() {
    }

    static Class<?> load(final Class<?> replacement) throws ClassNotFoundException {
        return load(replacement.getName());
    }

    static Class<?> load(final String name) throws ClassNotFoundException {
        return Class.forName(name, true, LOADER);
    }

    /**
     * The replacements are in a directory, everything of ViaVersion is in jars.
     */
    private static ClassLoader createLoader() {
        final List<URL> jars = new ArrayList<>();
        for (final String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            if (entry.endsWith(".jar")) {
                try {
                    jars.add(new File(entry).toURI().toURL());
                } catch (final MalformedURLException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        return new URLClassLoader(jars.toArray(new URL[0]), ClassLoader.getPlatformClassLoader());
    }

    /**
     * @return the public methods, constructors and fields that the class declares
     */
    static SortedSet<String> publicMembers(final Class<?> clazz) {
        final SortedSet<String> members = new TreeSet<>();
        for (final Method method : clazz.getDeclaredMethods()) {
            if (Modifier.isPublic(method.getModifiers())) {
                members.add(method.toGenericString());
            }
        }
        for (final Constructor<?> constructor : clazz.getConstructors()) {
            members.add(constructor.toGenericString());
        }
        for (final Field field : clazz.getFields()) {
            members.add(field.toGenericString());
        }
        return members;
    }

}
