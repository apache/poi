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

import org.openxmlformats.schemas.drawingml.x2006.main.STPresetShadowVal;

/**
 * Preset shadow types.
 *
 * @since 6.1.0
 */
public enum PresetShadow {
    SHADOW_1(STPresetShadowVal.SHDW_1),
    SHADOW_2(STPresetShadowVal.SHDW_2),
    SHADOW_3(STPresetShadowVal.SHDW_3),
    SHADOW_4(STPresetShadowVal.SHDW_4),
    SHADOW_5(STPresetShadowVal.SHDW_5),
    SHADOW_6(STPresetShadowVal.SHDW_6),
    SHADOW_7(STPresetShadowVal.SHDW_7),
    SHADOW_8(STPresetShadowVal.SHDW_8),
    SHADOW_9(STPresetShadowVal.SHDW_9),
    SHADOW_10(STPresetShadowVal.SHDW_10),
    SHADOW_11(STPresetShadowVal.SHDW_11),
    SHADOW_12(STPresetShadowVal.SHDW_12),
    SHADOW_13(STPresetShadowVal.SHDW_13),
    SHADOW_14(STPresetShadowVal.SHDW_14),
    SHADOW_15(STPresetShadowVal.SHDW_15),
    SHADOW_16(STPresetShadowVal.SHDW_16),
    SHADOW_17(STPresetShadowVal.SHDW_17),
    SHADOW_18(STPresetShadowVal.SHDW_18),
    SHADOW_19(STPresetShadowVal.SHDW_19),
    SHADOW_20(STPresetShadowVal.SHDW_20);

    final STPresetShadowVal.Enum underlying;

    PresetShadow(STPresetShadowVal.Enum ooxml) {
        this.underlying = ooxml;
    }

    private static final HashMap<STPresetShadowVal.Enum, PresetShadow> reverse = new HashMap<>();
    static {
        for (PresetShadow value : values()) {
            reverse.put(value.underlying, value);
        }
    }

    static PresetShadow valueOf(STPresetShadowVal.Enum ooxml) {
        return reverse.get(ooxml);
    }
}
