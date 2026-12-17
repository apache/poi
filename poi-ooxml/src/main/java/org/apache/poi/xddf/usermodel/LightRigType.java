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

import org.openxmlformats.schemas.drawingml.x2006.main.STLightRigType;

/**
 * Types of light rigs.
 *
 * @since 6.1.0
 */
public enum LightRigType {
    LEGACY_FLAT_1(STLightRigType.LEGACY_FLAT_1),
    LEGACY_FLAT_2(STLightRigType.LEGACY_FLAT_2),
    LEGACY_FLAT_3(STLightRigType.LEGACY_FLAT_3),
    LEGACY_FLAT_4(STLightRigType.LEGACY_FLAT_4),
    LEGACY_NORMAL_1(STLightRigType.LEGACY_NORMAL_1),
    LEGACY_NORMAL_2(STLightRigType.LEGACY_NORMAL_2),
    LEGACY_NORMAL_3(STLightRigType.LEGACY_NORMAL_3),
    LEGACY_NORMAL_4(STLightRigType.LEGACY_NORMAL_4),
    LEGACY_HARSH_1(STLightRigType.LEGACY_HARSH_1),
    LEGACY_HARSH_2(STLightRigType.LEGACY_HARSH_2),
    LEGACY_HARSH_3(STLightRigType.LEGACY_HARSH_3),
    LEGACY_HARSH_4(STLightRigType.LEGACY_HARSH_4),
    THREE_POINT(STLightRigType.THREE_PT),
    BALANCED(STLightRigType.BALANCED),
    SOFT(STLightRigType.SOFT),
    HARSH(STLightRigType.HARSH),
    FLOOD(STLightRigType.FLOOD),
    CONTRASTING(STLightRigType.CONTRASTING),
    MORNING(STLightRigType.MORNING),
    SUNRISE(STLightRigType.SUNRISE),
    SUNSET(STLightRigType.SUNSET),
    CHILLY(STLightRigType.CHILLY),
    FREEZING(STLightRigType.FREEZING),
    FLAT(STLightRigType.FLAT),
    TWO_POINT(STLightRigType.TWO_PT),
    GLOW(STLightRigType.GLOW),
    BRIGHT_ROOM(STLightRigType.BRIGHT_ROOM);

    final STLightRigType.Enum underlying;

    LightRigType(STLightRigType.Enum ooxml) {
        this.underlying = ooxml;
    }

    private static final HashMap<STLightRigType.Enum, LightRigType> reverse = new HashMap<>();
    static {
        for (LightRigType value : values()) {
            reverse.put(value.underlying, value);
        }
    }

    static LightRigType valueOf(STLightRigType.Enum ooxml) {
        return reverse.get(ooxml);
    }
}
