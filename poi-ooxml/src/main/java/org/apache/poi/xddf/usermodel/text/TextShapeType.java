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

import java.util.HashMap;

import org.openxmlformats.schemas.drawingml.x2006.main.STTextShapeType;

/**
 * Preset text shape types.
 *
 * @since 6.1.0
 */
public enum TextShapeType {
    TEXT_NO_SHAPE(STTextShapeType.TEXT_NO_SHAPE),
    TEXT_PLAIN(STTextShapeType.TEXT_PLAIN),
    TEXT_STOP(STTextShapeType.TEXT_STOP),
    TEXT_TRIANGLE(STTextShapeType.TEXT_TRIANGLE),
    TEXT_TRIANGLE_INVERTED(STTextShapeType.TEXT_TRIANGLE_INVERTED),
    TEXT_CHEVRON(STTextShapeType.TEXT_CHEVRON),
    TEXT_CHEVRON_INVERTED(STTextShapeType.TEXT_CHEVRON_INVERTED),
    TEXT_RING_INSIDE(STTextShapeType.TEXT_RING_INSIDE),
    TEXT_RING_OUTSIDE(STTextShapeType.TEXT_RING_OUTSIDE),
    TEXT_ARCH_UP(STTextShapeType.TEXT_ARCH_UP),
    TEXT_ARCH_DOWN(STTextShapeType.TEXT_ARCH_DOWN),
    TEXT_CIRCLE(STTextShapeType.TEXT_CIRCLE),
    TEXT_BUTTON(STTextShapeType.TEXT_BUTTON),
    TEXT_ARCH_UP_POUR(STTextShapeType.TEXT_ARCH_UP_POUR),
    TEXT_ARCH_DOWN_POUR(STTextShapeType.TEXT_ARCH_DOWN_POUR),
    TEXT_CIRCLE_POUR(STTextShapeType.TEXT_CIRCLE_POUR),
    TEXT_BUTTON_POUR(STTextShapeType.TEXT_BUTTON_POUR),
    TEXT_CURVE_UP(STTextShapeType.TEXT_CURVE_UP),
    TEXT_CURVE_DOWN(STTextShapeType.TEXT_CURVE_DOWN),
    TEXT_CAN_UP(STTextShapeType.TEXT_CAN_UP),
    TEXT_CAN_DOWN(STTextShapeType.TEXT_CAN_DOWN),
    TEXT_WAVE_1(STTextShapeType.TEXT_WAVE_1),
    TEXT_WAVE_2(STTextShapeType.TEXT_WAVE_2),
    TEXT_DOUBLE_WAVE_1(STTextShapeType.TEXT_DOUBLE_WAVE_1),
    TEXT_WAVE_4(STTextShapeType.TEXT_WAVE_4),
    TEXT_INFLATE(STTextShapeType.TEXT_INFLATE),
    TEXT_DEFLATE(STTextShapeType.TEXT_DEFLATE),
    TEXT_INFLATE_BOTTOM(STTextShapeType.TEXT_INFLATE_BOTTOM),
    TEXT_DEFLATE_BOTTOM(STTextShapeType.TEXT_DEFLATE_BOTTOM),
    TEXT_INFLATE_TOP(STTextShapeType.TEXT_INFLATE_TOP),
    TEXT_DEFLATE_TOP(STTextShapeType.TEXT_DEFLATE_TOP),
    TEXT_DEFLATE_INFLATE(STTextShapeType.TEXT_DEFLATE_INFLATE),
    TEXT_DEFLATE_INFLATE_DEFLATE(STTextShapeType.TEXT_DEFLATE_INFLATE_DEFLATE),
    TEXT_FADE_RIGHT(STTextShapeType.TEXT_FADE_RIGHT),
    TEXT_FADE_LEFT(STTextShapeType.TEXT_FADE_LEFT),
    TEXT_FADE_UP(STTextShapeType.TEXT_FADE_UP),
    TEXT_FADE_DOWN(STTextShapeType.TEXT_FADE_DOWN),
    TEXT_SLANT_UP(STTextShapeType.TEXT_SLANT_UP),
    TEXT_SLANT_DOWN(STTextShapeType.TEXT_SLANT_DOWN),
    TEXT_CASCADE_UP(STTextShapeType.TEXT_CASCADE_UP),
    TEXT_CASCADE_DOWN(STTextShapeType.TEXT_CASCADE_DOWN);

    final STTextShapeType.Enum underlying;

    TextShapeType(STTextShapeType.Enum ooxml) {
        this.underlying = ooxml;
    }

    private static final HashMap<STTextShapeType.Enum, TextShapeType> reverse = new HashMap<>();
    static {
        for (TextShapeType value : values()) {
            reverse.put(value.underlying, value);
        }
    }

    static TextShapeType valueOf(STTextShapeType.Enum ooxml) {
        return reverse.get(ooxml);
    }
}
