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
import org.openxmlformats.schemas.drawingml.x2006.main.CTEffectStyleItem;

/**
 * A single effect style of a theme format scheme.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFEffectStyle {
    private final CTEffectStyleItem item;

    @Internal
    public XDDFEffectStyle(CTEffectStyleItem item) {
        this.item = item;
    }

    @Internal
    public static XDDFEffectStyle of(CTEffectStyleItem item) {
        return item == null ? null : new XDDFEffectStyle(item);
    }

    @Internal
    public CTEffectStyleItem getXmlObject() {
        return item;
    }

    public XDDFEffectList getEffectList() {
        return item.isSetEffectLst() ? new XDDFEffectList(item.getEffectLst()) : null;
    }

    public XDDFEffectList getOrCreateEffectList() {
        return new XDDFEffectList(
            item.isSetEffectLst() ? item.getEffectLst() : item.addNewEffectLst());
    }

    public XDDFScene3D getScene3D() {
        return item.isSetScene3D() ? XDDFScene3D.of(item.getScene3D()) : null;
    }

    public XDDFShape3D getShape3D() {
        return item.isSetSp3D() ? XDDFShape3D.of(item.getSp3D()) : null;
    }
}
