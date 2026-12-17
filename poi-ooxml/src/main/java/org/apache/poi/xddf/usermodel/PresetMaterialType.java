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

import org.openxmlformats.schemas.drawingml.x2006.main.STPresetMaterialType;

/**
 * Preset material types for 3D shapes.
 *
 * @since 6.1.0
 */
public enum PresetMaterialType {
    LEGACY_MATTE(STPresetMaterialType.LEGACY_MATTE),
    LEGACY_PLASTIC(STPresetMaterialType.LEGACY_PLASTIC),
    LEGACY_METAL(STPresetMaterialType.LEGACY_METAL),
    LEGACY_WIREFRAME(STPresetMaterialType.LEGACY_WIREFRAME),
    MATTE(STPresetMaterialType.MATTE),
    PLASTIC(STPresetMaterialType.PLASTIC),
    METAL(STPresetMaterialType.METAL),
    WARM_MATTE(STPresetMaterialType.WARM_MATTE),
    TRANSLUCENT_POWDER(STPresetMaterialType.TRANSLUCENT_POWDER),
    POWDER(STPresetMaterialType.POWDER),
    DARK_EDGE(STPresetMaterialType.DK_EDGE),
    SOFT_EDGE(STPresetMaterialType.SOFT_EDGE),
    CLEAR(STPresetMaterialType.CLEAR),
    FLAT(STPresetMaterialType.FLAT),
    SOFT_METAL(STPresetMaterialType.SOFTMETAL);

    final STPresetMaterialType.Enum underlying;

    PresetMaterialType(STPresetMaterialType.Enum ooxml) {
        this.underlying = ooxml;
    }

    private static final HashMap<STPresetMaterialType.Enum, PresetMaterialType> reverse = new HashMap<>();
    static {
        for (PresetMaterialType value : values()) {
            reverse.put(value.underlying, value);
        }
    }

    static PresetMaterialType valueOf(STPresetMaterialType.Enum ooxml) {
        return reverse.get(ooxml);
    }
}
