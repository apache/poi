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

import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTablePartStyle;

/**
 * The style of a single table part, e.g. the first row or a banded column.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFTablePartStyle {
    private final CTTablePartStyle part;

    @Internal
    public XDDFTablePartStyle(CTTablePartStyle part) {
        this.part = part;
    }

    @Internal
    public static XDDFTablePartStyle of(CTTablePartStyle part) {
        return part == null ? null : new XDDFTablePartStyle(part);
    }

    @Internal
    public CTTablePartStyle getXmlObject() {
        return part;
    }

    public XDDFTableStyleTextStyle getTextStyle() {
        return part.isSetTcTxStyle() ? new XDDFTableStyleTextStyle(part.getTcTxStyle()) : null;
    }

    public XDDFTableStyleTextStyle getOrCreateTextStyle() {
        return new XDDFTableStyleTextStyle(part.isSetTcTxStyle() ? part.getTcTxStyle() : part.addNewTcTxStyle());
    }

    public XDDFTableStyleCellStyle getCellStyle() {
        return part.isSetTcStyle() ? new XDDFTableStyleCellStyle(part.getTcStyle()) : null;
    }

    public XDDFTableStyleCellStyle getOrCreateCellStyle() {
        return new XDDFTableStyleCellStyle(part.isSetTcStyle() ? part.getTcStyle() : part.addNewTcStyle());
    }
}
