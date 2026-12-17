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
import org.openxmlformats.schemas.drawingml.x2006.main.CTSupplementalFont;

/**
 * A supplemental font, as defined in a theme font collection.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFSupplementalFont {
    private final CTSupplementalFont font;

    @Internal
    public XDDFSupplementalFont(CTSupplementalFont font) {
        this.font = font;
    }

    @Internal
    public static XDDFSupplementalFont of(CTSupplementalFont font) {
        return font == null ? null : new XDDFSupplementalFont(font);
    }

    @Internal
    public CTSupplementalFont getXmlObject() {
        return font;
    }

    public String getScript() {
        return font.getScript();
    }

    public void setScript(String script) {
        font.setScript(script);
    }

    public String getTypeface() {
        return font.getTypeface();
    }

    public void setTypeface(String typeface) {
        font.setTypeface(typeface);
    }
}
