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

package org.apache.poi.xddf.usermodel;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.STBevelPresetType;
import org.openxmlformats.schemas.drawingml.x2006.main.STBlendMode;
import org.openxmlformats.schemas.drawingml.x2006.main.STBlipCompression;
import org.openxmlformats.schemas.drawingml.x2006.main.STColorSchemeIndex;
import org.openxmlformats.schemas.drawingml.x2006.main.STEffectContainerType;
import org.openxmlformats.schemas.drawingml.x2006.main.STFontCollectionIndex;
import org.openxmlformats.schemas.drawingml.x2006.main.STLightRigDirection;
import org.openxmlformats.schemas.drawingml.x2006.main.STLightRigType;
import org.openxmlformats.schemas.drawingml.x2006.main.STOnOffStyleType;
import org.openxmlformats.schemas.drawingml.x2006.main.STPathFillMode;
import org.openxmlformats.schemas.drawingml.x2006.main.STPresetCameraType;
import org.openxmlformats.schemas.drawingml.x2006.main.STPresetMaterialType;
import org.openxmlformats.schemas.drawingml.x2006.main.STPresetShadowVal;

class TestXDDFEnums {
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
    void testFontCollectionIndex() {
        assertBijection(STFontCollectionIndex.Enum.class, FontCollectionIndex.values(),
                FontCollectionIndex::valueOf, value -> value.underlying);
    }

    @Test
    void testColorSchemeIndex() {
        assertBijection(STColorSchemeIndex.Enum.class, ColorSchemeIndex.values(),
                ColorSchemeIndex::valueOf, value -> value.underlying);
    }

    @Test
    void testBlipCompression() {
        assertBijection(STBlipCompression.Enum.class, BlipCompression.values(),
                BlipCompression::valueOf, value -> value.underlying);
    }

    @Test
    void testBlendMode() {
        assertBijection(STBlendMode.Enum.class, BlendMode.values(),
                BlendMode::valueOf, value -> value.underlying);
    }

    @Test
    void testEffectContainerType() {
        assertBijection(STEffectContainerType.Enum.class, EffectContainerType.values(),
                EffectContainerType::valueOf, value -> value.underlying);
    }

    @Test
    void testPathFillMode() {
        assertBijection(STPathFillMode.Enum.class, PathFillMode.values(),
                PathFillMode::valueOf, value -> value.underlying);
    }

    @Test
    void testOnOffStyleType() {
        assertBijection(STOnOffStyleType.Enum.class, OnOffStyleType.values(),
                OnOffStyleType::valueOf, value -> value.underlying);
    }

    @Test
    void testBevelPresetType() {
        assertBijection(STBevelPresetType.Enum.class, BevelPresetType.values(),
                BevelPresetType::valueOf, value -> value.underlying);
    }

    @Test
    void testPresetMaterialType() {
        assertBijection(STPresetMaterialType.Enum.class, PresetMaterialType.values(),
                PresetMaterialType::valueOf, value -> value.underlying);
    }

    @Test
    void testPresetShadow() {
        assertBijection(STPresetShadowVal.Enum.class, PresetShadow.values(),
                PresetShadow::valueOf, value -> value.underlying);
    }

    @Test
    void testPresetCameraType() {
        assertBijection(STPresetCameraType.Enum.class, PresetCameraType.values(),
                PresetCameraType::valueOf, value -> value.underlying);
    }

    @Test
    void testLightRigDirection() {
        assertBijection(STLightRigDirection.Enum.class, LightRigDirection.values(),
                LightRigDirection::valueOf, value -> value.underlying);
    }

    @Test
    void testLightRigType() {
        assertBijection(STLightRigType.Enum.class, LightRigType.values(),
                LightRigType::valueOf, value -> value.underlying);
    }
}
