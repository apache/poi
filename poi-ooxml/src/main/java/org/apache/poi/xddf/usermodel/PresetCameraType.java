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

import org.openxmlformats.schemas.drawingml.x2006.main.STPresetCameraType;

/**
 * Preset camera types for 3D scenes.
 *
 * @since 6.1.0
 */
public enum PresetCameraType {
    LEGACY_OBLIQUE_TOP_LEFT(STPresetCameraType.LEGACY_OBLIQUE_TOP_LEFT),
    LEGACY_OBLIQUE_TOP(STPresetCameraType.LEGACY_OBLIQUE_TOP),
    LEGACY_OBLIQUE_TOP_RIGHT(STPresetCameraType.LEGACY_OBLIQUE_TOP_RIGHT),
    LEGACY_OBLIQUE_LEFT(STPresetCameraType.LEGACY_OBLIQUE_LEFT),
    LEGACY_OBLIQUE_FRONT(STPresetCameraType.LEGACY_OBLIQUE_FRONT),
    LEGACY_OBLIQUE_RIGHT(STPresetCameraType.LEGACY_OBLIQUE_RIGHT),
    LEGACY_OBLIQUE_BOTTOM_LEFT(STPresetCameraType.LEGACY_OBLIQUE_BOTTOM_LEFT),
    LEGACY_OBLIQUE_BOTTOM(STPresetCameraType.LEGACY_OBLIQUE_BOTTOM),
    LEGACY_OBLIQUE_BOTTOM_RIGHT(STPresetCameraType.LEGACY_OBLIQUE_BOTTOM_RIGHT),
    LEGACY_PERSPECTIVE_TOP_LEFT(STPresetCameraType.LEGACY_PERSPECTIVE_TOP_LEFT),
    LEGACY_PERSPECTIVE_TOP(STPresetCameraType.LEGACY_PERSPECTIVE_TOP),
    LEGACY_PERSPECTIVE_TOP_RIGHT(STPresetCameraType.LEGACY_PERSPECTIVE_TOP_RIGHT),
    LEGACY_PERSPECTIVE_LEFT(STPresetCameraType.LEGACY_PERSPECTIVE_LEFT),
    LEGACY_PERSPECTIVE_FRONT(STPresetCameraType.LEGACY_PERSPECTIVE_FRONT),
    LEGACY_PERSPECTIVE_RIGHT(STPresetCameraType.LEGACY_PERSPECTIVE_RIGHT),
    LEGACY_PERSPECTIVE_BOTTOM_LEFT(STPresetCameraType.LEGACY_PERSPECTIVE_BOTTOM_LEFT),
    LEGACY_PERSPECTIVE_BOTTOM(STPresetCameraType.LEGACY_PERSPECTIVE_BOTTOM),
    LEGACY_PERSPECTIVE_BOTTOM_RIGHT(STPresetCameraType.LEGACY_PERSPECTIVE_BOTTOM_RIGHT),
    ORTHOGRAPHIC_FRONT(STPresetCameraType.ORTHOGRAPHIC_FRONT),
    ISOMETRIC_TOP_UP(STPresetCameraType.ISOMETRIC_TOP_UP),
    ISOMETRIC_TOP_DOWN(STPresetCameraType.ISOMETRIC_TOP_DOWN),
    ISOMETRIC_BOTTOM_UP(STPresetCameraType.ISOMETRIC_BOTTOM_UP),
    ISOMETRIC_BOTTOM_DOWN(STPresetCameraType.ISOMETRIC_BOTTOM_DOWN),
    ISOMETRIC_LEFT_UP(STPresetCameraType.ISOMETRIC_LEFT_UP),
    ISOMETRIC_LEFT_DOWN(STPresetCameraType.ISOMETRIC_LEFT_DOWN),
    ISOMETRIC_RIGHT_UP(STPresetCameraType.ISOMETRIC_RIGHT_UP),
    ISOMETRIC_RIGHT_DOWN(STPresetCameraType.ISOMETRIC_RIGHT_DOWN),
    ISOMETRIC_OFF_AXIS_1_LEFT(STPresetCameraType.ISOMETRIC_OFF_AXIS_1_LEFT),
    ISOMETRIC_OFF_AXIS_1_RIGHT(STPresetCameraType.ISOMETRIC_OFF_AXIS_1_RIGHT),
    ISOMETRIC_OFF_AXIS_1_TOP(STPresetCameraType.ISOMETRIC_OFF_AXIS_1_TOP),
    ISOMETRIC_OFF_AXIS_2_LEFT(STPresetCameraType.ISOMETRIC_OFF_AXIS_2_LEFT),
    ISOMETRIC_OFF_AXIS_2_RIGHT(STPresetCameraType.ISOMETRIC_OFF_AXIS_2_RIGHT),
    ISOMETRIC_OFF_AXIS_2_TOP(STPresetCameraType.ISOMETRIC_OFF_AXIS_2_TOP),
    ISOMETRIC_OFF_AXIS_3_LEFT(STPresetCameraType.ISOMETRIC_OFF_AXIS_3_LEFT),
    ISOMETRIC_OFF_AXIS_3_RIGHT(STPresetCameraType.ISOMETRIC_OFF_AXIS_3_RIGHT),
    ISOMETRIC_OFF_AXIS_3_BOTTOM(STPresetCameraType.ISOMETRIC_OFF_AXIS_3_BOTTOM),
    ISOMETRIC_OFF_AXIS_4_LEFT(STPresetCameraType.ISOMETRIC_OFF_AXIS_4_LEFT),
    ISOMETRIC_OFF_AXIS_4_RIGHT(STPresetCameraType.ISOMETRIC_OFF_AXIS_4_RIGHT),
    ISOMETRIC_OFF_AXIS_4_BOTTOM(STPresetCameraType.ISOMETRIC_OFF_AXIS_4_BOTTOM),
    OBLIQUE_TOP_LEFT(STPresetCameraType.OBLIQUE_TOP_LEFT),
    OBLIQUE_TOP(STPresetCameraType.OBLIQUE_TOP),
    OBLIQUE_TOP_RIGHT(STPresetCameraType.OBLIQUE_TOP_RIGHT),
    OBLIQUE_LEFT(STPresetCameraType.OBLIQUE_LEFT),
    OBLIQUE_RIGHT(STPresetCameraType.OBLIQUE_RIGHT),
    OBLIQUE_BOTTOM_LEFT(STPresetCameraType.OBLIQUE_BOTTOM_LEFT),
    OBLIQUE_BOTTOM(STPresetCameraType.OBLIQUE_BOTTOM),
    OBLIQUE_BOTTOM_RIGHT(STPresetCameraType.OBLIQUE_BOTTOM_RIGHT),
    PERSPECTIVE_FRONT(STPresetCameraType.PERSPECTIVE_FRONT),
    PERSPECTIVE_LEFT(STPresetCameraType.PERSPECTIVE_LEFT),
    PERSPECTIVE_RIGHT(STPresetCameraType.PERSPECTIVE_RIGHT),
    PERSPECTIVE_ABOVE(STPresetCameraType.PERSPECTIVE_ABOVE),
    PERSPECTIVE_BELOW(STPresetCameraType.PERSPECTIVE_BELOW),
    PERSPECTIVE_ABOVE_LEFT_FACING(STPresetCameraType.PERSPECTIVE_ABOVE_LEFT_FACING),
    PERSPECTIVE_ABOVE_RIGHT_FACING(STPresetCameraType.PERSPECTIVE_ABOVE_RIGHT_FACING),
    PERSPECTIVE_CONTRASTING_LEFT_FACING(STPresetCameraType.PERSPECTIVE_CONTRASTING_LEFT_FACING),
    PERSPECTIVE_CONTRASTING_RIGHT_FACING(STPresetCameraType.PERSPECTIVE_CONTRASTING_RIGHT_FACING),
    PERSPECTIVE_HEROIC_LEFT_FACING(STPresetCameraType.PERSPECTIVE_HEROIC_LEFT_FACING),
    PERSPECTIVE_HEROIC_RIGHT_FACING(STPresetCameraType.PERSPECTIVE_HEROIC_RIGHT_FACING),
    PERSPECTIVE_HEROIC_EXTREME_LEFT_FACING(STPresetCameraType.PERSPECTIVE_HEROIC_EXTREME_LEFT_FACING),
    PERSPECTIVE_HEROIC_EXTREME_RIGHT_FACING(STPresetCameraType.PERSPECTIVE_HEROIC_EXTREME_RIGHT_FACING),
    PERSPECTIVE_RELAXED(STPresetCameraType.PERSPECTIVE_RELAXED),
    PERSPECTIVE_RELAXED_MODERATELY(STPresetCameraType.PERSPECTIVE_RELAXED_MODERATELY);

    final STPresetCameraType.Enum underlying;

    PresetCameraType(STPresetCameraType.Enum ooxml) {
        this.underlying = ooxml;
    }

    private static final HashMap<STPresetCameraType.Enum, PresetCameraType> reverse = new HashMap<>();
    static {
        for (PresetCameraType value : values()) {
            reverse.put(value.underlying, value);
        }
    }

    static PresetCameraType valueOf(STPresetCameraType.Enum ooxml) {
        return reverse.get(ooxml);
    }
}
