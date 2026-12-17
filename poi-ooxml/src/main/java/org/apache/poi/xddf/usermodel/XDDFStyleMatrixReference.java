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
import org.openxmlformats.schemas.drawingml.x2006.main.CTStyleMatrixReference;

/**
 * A reference into the theme style matrix, optionally combined with a color.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFStyleMatrixReference {
    private final CTStyleMatrixReference reference;

    @Internal
    public XDDFStyleMatrixReference(CTStyleMatrixReference reference) {
        this.reference = reference;
    }

    @Internal
    public static XDDFStyleMatrixReference of(CTStyleMatrixReference reference) {
        return reference == null ? null : new XDDFStyleMatrixReference(reference);
    }

    @Internal
    public CTStyleMatrixReference getXmlObject() {
        return reference;
    }

    public long getIndex() {
        return reference.getIdx();
    }

    public void setIndex(long index) {
        reference.setIdx(index);
    }

    public XDDFColor getColor() {
        return XDDFColorChoice.get(reference);
    }

    public void setColor(XDDFColor color) {
        XDDFColorChoice.set(reference, color);
    }
}
