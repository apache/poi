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

import java.util.HashMap;

import org.openxmlformats.schemas.drawingml.x2006.main.STBevelPresetType;

/**
 * Preset bevel types for 3D shapes.
 *
 * @since 6.1.0
 */
public enum BevelPresetType {
    RELAXED_INSET(STBevelPresetType.RELAXED_INSET),
    CIRCLE(STBevelPresetType.CIRCLE),
    SLOPE(STBevelPresetType.SLOPE),
    CROSS(STBevelPresetType.CROSS),
    ANGLE(STBevelPresetType.ANGLE),
    SOFT_ROUND(STBevelPresetType.SOFT_ROUND),
    CONVEX(STBevelPresetType.CONVEX),
    COOL_SLANT(STBevelPresetType.COOL_SLANT),
    DIVOT(STBevelPresetType.DIVOT),
    RIBLET(STBevelPresetType.RIBLET),
    HARD_EDGE(STBevelPresetType.HARD_EDGE),
    ART_DECO(STBevelPresetType.ART_DECO);

    final STBevelPresetType.Enum underlying;

    BevelPresetType(STBevelPresetType.Enum ooxml) {
        this.underlying = ooxml;
    }

    private static final HashMap<STBevelPresetType.Enum, BevelPresetType> reverse = new HashMap<>();
    static {
        for (BevelPresetType value : values()) {
            reverse.put(value.underlying, value);
        }
    }

    static BevelPresetType valueOf(STBevelPresetType.Enum ooxml) {
        return reverse.get(ooxml);
    }
}
