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

import org.apache.poi.util.Internal;
import org.openxmlformats.schemas.drawingml.x2006.main.STTextVerticalType;

/**
 * Vertical text orientations.
 *
 * @since 6.1.0
 */
public enum TextVerticalType {
    HORIZONTAL(STTextVerticalType.HORZ),
    VERTICAL(STTextVerticalType.VERT),
    VERTICAL_270(STTextVerticalType.VERT_270),
    WORD_ART_VERTICAL(STTextVerticalType.WORD_ART_VERT),
    EAST_ASIAN_VERTICAL(STTextVerticalType.EA_VERT),
    MONGOLIAN_VERTICAL(STTextVerticalType.MONGOLIAN_VERT),
    WORD_ART_VERTICAL_RTL(STTextVerticalType.WORD_ART_VERT_RTL);

    final STTextVerticalType.Enum underlying;

    TextVerticalType(STTextVerticalType.Enum ooxml) {
        this.underlying = ooxml;
    }

    private static final HashMap<STTextVerticalType.Enum, TextVerticalType> reverse = new HashMap<>();
    static {
        for (TextVerticalType value : values()) {
            reverse.put(value.underlying, value);
        }
    }

    public static TextVerticalType valueOf(STTextVerticalType.Enum ooxml) {
        return reverse.get(ooxml);
    }

    @Internal
    public STTextVerticalType.Enum toOoxml() {
        return underlying;
    }
}
