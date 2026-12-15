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

import org.openxmlformats.schemas.drawingml.x2006.main.STOnOffStyleType;

/**
 * On/off style values.
 *
 * @since 6.1.0
 */
public enum OnOffStyleType {
    ON(STOnOffStyleType.ON),
    OFF(STOnOffStyleType.OFF),
    DEFAULT(STOnOffStyleType.DEF);

    final STOnOffStyleType.Enum underlying;

    OnOffStyleType(STOnOffStyleType.Enum ooxml) {
        this.underlying = ooxml;
    }

    private static final HashMap<STOnOffStyleType.Enum, OnOffStyleType> reverse = new HashMap<>();
    static {
        for (OnOffStyleType value : values()) {
            reverse.put(value.underlying, value);
        }
    }

    static OnOffStyleType valueOf(STOnOffStyleType.Enum ooxml) {
        return reverse.get(ooxml);
    }
}
