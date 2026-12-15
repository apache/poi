/*
 *  ====================================================================
 *    Licensed to the Apache Software Foundation (ASF) under one or more
 *    contributor license agreements.  See the NOTICE file distributed with
 *    this work for additional information regarding copyright ownership.
 *    The ASF licenses this file to You under the Apache License, Version 2.0
 *    (the "License"); you may not use this file except in compliance with
 *    the License.  You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 * ====================================================================
 */

package org.apache.poi.xslf.usermodel;

import org.apache.poi.util.Internal;
import org.apache.poi.xddf.usermodel.XDDFTablePartStyle;
import org.apache.poi.xddf.usermodel.XDDFTableStyle;
import org.apache.poi.xddf.usermodel.XDDFTableStyleTextStyle;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTablePartStyle;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableStyle;

/**
 * Represents a table style in a .pptx presentation
 */
public class XSLFTableStyle {
    private final XDDFTableStyle _tblStyle;

    public enum TablePartStyle {
        wholeTbl, band1H, band2H, band1V, band2V, firstCol, lastCol, firstRow, lastRow, seCell, swCell, neCell, nwCell
    }

    /*package*/ XSLFTableStyle(XDDFTableStyle style){
        _tblStyle = style;
    }

    public CTTableStyle getXmlObject(){
        return _tblStyle.getXmlObject();
    }

    public String getStyleName(){
        return _tblStyle.getStyleName();
    }

    public String getStyleId(){
        return _tblStyle.getStyleId();
    }

    /**
     * @param part the table part to read
     * @return the text style of the given table part, or null if none is defined
     * @since 6.1.0
     */
    public XDDFTableStyleTextStyle getTextStyle(TablePartStyle part) {
        XDDFTablePartStyle tps = getDrawingTablePartStyle(part);
        return tps == null ? null : tps.getTextStyle();
    }

    /**
     * @since 3.15-beta2
     */
    protected CTTablePartStyle getTablePartStyle(TablePartStyle tps) {
        XDDFTablePartStyle part = getDrawingTablePartStyle(tps);
        return part == null ? null : part.getXmlObject();
    }

    /**
     * @since 6.1.0
     */
    @Internal
    protected XDDFTablePartStyle getDrawingTablePartStyle(TablePartStyle tps) {
        return _tblStyle.getPartStyle(XDDFTableStyle.TablePart.valueOf(tps.name()));
    }
}
