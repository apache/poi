/* ====================================================================
   Licensed to the Apache Software Foundation (ASF) under one or more
   contributor license agreements.  See the NOTICE file distributed with
   this work for additional information regarding copyright ownership.
   The ASF licenses this file to You under the Apache License, Version 2.0
   (the "License"); you may not use this file except in compliance with
   the License.  You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
==================================================================== */

package org.apache.poi.xddf.usermodel.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextBodyProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.STTextHorzOverflowType;
import org.openxmlformats.schemas.drawingml.x2006.main.STTextShapeType;
import org.openxmlformats.schemas.drawingml.x2006.main.STTextVertOverflowType;
import org.openxmlformats.schemas.drawingml.x2006.main.STTextVerticalType;
import org.openxmlformats.schemas.drawingml.x2006.main.STTextWrappingType;

class TestXDDFTextEnums {
    private static <S, W> void assertBijection(
            Class<S> schemaEnum, W[] wrappers,
            Function<S, W> fromSchema, Function<W, S> toSchema) {
        List<S> schemaValues = new ArrayList<>();
        for (Field field : schemaEnum.getEnclosingClass().getFields()) {
            if (Modifier.isStatic(field.getModifiers()) && schemaEnum.isAssignableFrom(field.getType())) {
                try {
                    schemaValues.add(schemaEnum.cast(field.get(null)));
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException("cannot read schema enum value", e);
                }
            }
        }
        assertFalse(schemaValues.isEmpty(), "no schema enum values found");
        assertEquals(schemaValues.size(), wrappers.length, "wrapper value count differs from schema");

        for (S schemaValue : schemaValues) {
            assertNotNull(fromSchema.apply(schemaValue), "missing wrapper for " + schemaValue);
        }
        for (W wrapper : wrappers) {
            assertSame(wrapper, fromSchema.apply(toSchema.apply(wrapper)),
                    "wrong mapping for " + wrapper);
        }
    }

    @Test
    void testTextShapeType() {
        assertBijection(STTextShapeType.Enum.class, TextShapeType.values(),
                TextShapeType::valueOf, value -> value.underlying);
    }

    @Test
    void testTextVerticalType() {
        assertBijection(STTextVerticalType.Enum.class, TextVerticalType.values(),
                TextVerticalType::valueOf, value -> value.underlying);
    }

    @Test
    void testTextVerticalOverflow() {
        assertBijection(STTextVertOverflowType.Enum.class, TextVerticalOverflow.values(),
                TextVerticalOverflow::valueOf, value -> value.underlying);
    }

    @Test
    void testTextHorizontalOverflow() {
        assertBijection(STTextHorzOverflowType.Enum.class, TextHorizontalOverflow.values(),
                TextHorizontalOverflow::valueOf, value -> value.underlying);
    }

    @Test
    void testTextWrappingType() {
        assertBijection(STTextWrappingType.Enum.class, TextWrappingType.values(),
                TextWrappingType::valueOf, value -> value.underlying);
    }

    @Test
    void testBodyPropertiesWiring() {
        XDDFBodyProperties body = new XDDFBodyProperties(CTTextBodyProperties.Factory.newInstance());
        assertNull(body.getVerticalType());
        assertNull(body.getVerticalOverflow());
        assertNull(body.getHorizontalOverflow());
        assertNull(body.getTextWrapping());
        assertNull(body.getTextShape());

        body.setVerticalType(TextVerticalType.WORD_ART_VERTICAL);
        body.setVerticalOverflow(TextVerticalOverflow.ELLIPSIS);
        body.setHorizontalOverflow(TextHorizontalOverflow.CLIP);
        body.setTextWrapping(TextWrappingType.SQUARE);
        body.setTextShape(TextShapeType.TEXT_ARCH_UP);
        assertEquals(TextVerticalType.WORD_ART_VERTICAL, body.getVerticalType());
        assertEquals(TextVerticalOverflow.ELLIPSIS, body.getVerticalOverflow());
        assertEquals(TextHorizontalOverflow.CLIP, body.getHorizontalOverflow());
        assertEquals(TextWrappingType.SQUARE, body.getTextWrapping());
        assertEquals(TextShapeType.TEXT_ARCH_UP, body.getTextShape());

        body.setVerticalType(null);
        body.setVerticalOverflow(null);
        body.setHorizontalOverflow(null);
        body.setTextWrapping(null);
        body.setTextShape(null);
        assertNull(body.getVerticalType());
        assertNull(body.getVerticalOverflow());
        assertNull(body.getHorizontalOverflow());
        assertNull(body.getTextWrapping());
        assertNull(body.getTextShape());
    }
}
