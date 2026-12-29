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

import com.viaversion.viaversion.api.type.types.LongArrayType;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Method;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

/**
 * Compares the long array type for Java 8 with ViaVersion's own.
 */
class LongArrayTypeTest {

    @Test
    void replacesTheOriginal() throws Exception {
        final Class<?> original = OriginalClasses.load(LongArrayType.class);
        assertNotSame(original, LongArrayType.class);
        assertEquals(OriginalClasses.publicMembers(original), OriginalClasses.publicMembers(LongArrayType.class));
    }

    /**
     * The original treats arrays from 32 longs on differently.
     */
    @ParameterizedTest
    @ValueSource(ints = {0, 1, 31, 32, 33, 1000})
    void writesTheSameAsTheOriginal(final int length) throws Exception {
        final long[] values = new Random(length).longs(length).toArray();

        final ByteBuf buffer = Unpooled.buffer();
        final LongArrayType type = new LongArrayType();
        type.write(buffer, values);
        final byte[] written = new byte[buffer.readableBytes()];
        buffer.getBytes(0, written);
        assertArrayEquals(writeWithOriginal(values), written);

        assertArrayEquals(values, type.read(buffer));
        assertEquals(0, buffer.readableBytes());
    }

    private static byte[] writeWithOriginal(final long[] values) throws ReflectiveOperationException {
        // The original also uses its own classes of Netty
        final Class<?> bufferClass = OriginalClasses.load(ByteBuf.class);
        final Object buffer = OriginalClasses.load(Unpooled.class).getMethod("buffer").invoke(null);
        final Class<?> original = OriginalClasses.load(LongArrayType.class);
        final Method write = original.getMethod("write", bufferClass, long[].class);
        write.invoke(original.getConstructor().newInstance(), buffer, values);

        final byte[] written = new byte[(int) bufferClass.getMethod("readableBytes").invoke(buffer)];
        bufferClass.getMethod("getBytes", int.class, byte[].class).invoke(buffer, 0, written);
        return written;
    }

}
