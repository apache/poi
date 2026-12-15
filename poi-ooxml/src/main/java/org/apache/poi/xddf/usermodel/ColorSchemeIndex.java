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

import org.openxmlformats.schemas.drawingml.x2006.main.STColorSchemeIndex;

/**
 * Indexes into a color scheme.
 *
 * @since 6.1.0
 */
public enum ColorSchemeIndex {
    DARK_1(STColorSchemeIndex.DK_1),
    LIGHT_1(STColorSchemeIndex.LT_1),
    DARK_2(STColorSchemeIndex.DK_2),
    LIGHT_2(STColorSchemeIndex.LT_2),
    ACCENT_1(STColorSchemeIndex.ACCENT_1),
    ACCENT_2(STColorSchemeIndex.ACCENT_2),
    ACCENT_3(STColorSchemeIndex.ACCENT_3),
    ACCENT_4(STColorSchemeIndex.ACCENT_4),
    ACCENT_5(STColorSchemeIndex.ACCENT_5),
    ACCENT_6(STColorSchemeIndex.ACCENT_6),
    LINK(STColorSchemeIndex.HLINK),
    FOLLOWED_LINK(STColorSchemeIndex.FOL_HLINK);

    final STColorSchemeIndex.Enum underlying;

    ColorSchemeIndex(STColorSchemeIndex.Enum ooxml) {
        this.underlying = ooxml;
    }

    private static final HashMap<STColorSchemeIndex.Enum, ColorSchemeIndex> reverse = new HashMap<>();
    static {
        for (ColorSchemeIndex value : values()) {
            reverse.put(value.underlying, value);
        }
    }

    public static ColorSchemeIndex valueOf(STColorSchemeIndex.Enum ooxml) {
        return reverse.get(ooxml);
    }

    public static ColorSchemeIndex fromOoxmlName(String name) {
        if (name == null) {
            return null;
        }
        for (ColorSchemeIndex value : values()) {
            if (value.getOoxmlName().equals(name)) {
                return value;
            }
        }
        return null;
    }

    public String getOoxmlName() {
        return underlying.toString();
    }
}
