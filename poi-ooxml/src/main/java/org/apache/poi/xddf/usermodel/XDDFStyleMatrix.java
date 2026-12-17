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

import java.util.Arrays;
import java.util.List;

import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.openxmlformats.schemas.drawingml.x2006.main.CTBackgroundFillStyleList;
import org.openxmlformats.schemas.drawingml.x2006.main.CTEffectStyleItem;
import org.openxmlformats.schemas.drawingml.x2006.main.CTFillStyleList;
import org.openxmlformats.schemas.drawingml.x2006.main.CTStyleMatrix;

/**
 * The format scheme of a theme, also called the style matrix.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFStyleMatrix {
    private final CTStyleMatrix matrix;

    @Internal
    public XDDFStyleMatrix(CTStyleMatrix matrix) {
        this.matrix = matrix;
    }

    @Internal
    public static XDDFStyleMatrix of(CTStyleMatrix matrix) {
        return matrix == null ? null : new XDDFStyleMatrix(matrix);
    }

    @Internal
    public CTStyleMatrix getXmlObject() {
        return matrix;
    }

    public String getName() {
        return matrix.getName();
    }

    public void setName(String name) {
        matrix.setName(name);
    }

    public XDDFLineStyleList getLineStyleList() {
        return XDDFLineStyleList.of(matrix.getLnStyleLst());
    }

    public XDDFLineStyleList getOrCreateLineStyleList() {
        return XDDFLineStyleList.of(
            matrix.getLnStyleLst() == null ? matrix.addNewLnStyleLst() : matrix.getLnStyleLst());
    }

    public List<XDDFEffectStyle> getEffectStyles() {
        if (matrix.getEffectStyleLst() == null) {
            return List.of();
        }
        return Arrays.stream(matrix.getEffectStyleLst().getEffectStyleArray())
            .map(XDDFEffectStyle::of)
            .toList();
    }

    public XDDFEffectStyle getEffectStyle(int index) {
        return matrix.getEffectStyleLst() == null
            ? null
            : XDDFEffectStyle.of(matrix.getEffectStyleLst().getEffectStyleArray(index));
    }

    @Internal
    public CTFillStyleList getFillStyleList() {
        return matrix.getFillStyleLst();
    }

    @Internal
    public CTBackgroundFillStyleList getBackgroundFillStyleList() {
        return matrix.getBgFillStyleLst();
    }

    @Internal
    public CTEffectStyleItem getEffectStyleItem(int index) {
        return matrix.getEffectStyleLst() == null
            ? null
            : matrix.getEffectStyleLst().getEffectStyleArray(index);
    }
}
