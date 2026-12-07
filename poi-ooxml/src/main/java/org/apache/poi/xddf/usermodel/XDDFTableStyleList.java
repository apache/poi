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
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableStyleList;

/**
 * The list of table styles of a presentation.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFTableStyleList {
    private final CTTableStyleList list;

    @Internal
    public XDDFTableStyleList(CTTableStyleList list) {
        this.list = list;
    }

    @Internal
    public static XDDFTableStyleList of(CTTableStyleList list) {
        return list == null ? null : new XDDFTableStyleList(list);
    }

    @Internal
    public CTTableStyleList getXmlObject() {
        return list;
    }

    public int size() {
        return list.sizeOfTblStyleArray();
    }

    public XDDFTableStyle get(int index) {
        return XDDFTableStyle.of(list.getTblStyleArray(index));
    }

    public XDDFTableStyle addStyle() {
        return XDDFTableStyle.of(list.addNewTblStyle());
    }

    public List<XDDFTableStyle> getStyles() {
        return Arrays.stream(list.getTblStyleArray()).map(XDDFTableStyle::of).toList();
    }

    public String getDefaultStyleId() {
        return list.getDef();
    }

    public void setDefaultStyleId(String styleId) {
        list.setDef(styleId);
    }
}
