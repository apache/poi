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

import java.io.IOException;
import java.io.OutputStream;

import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.apache.xmlbeans.XmlOptions;
import org.openxmlformats.schemas.drawingml.x2006.main.CTOfficeStyleSheet;

/**
 * An office style sheet, the root element of a theme part.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFOfficeStyleSheet {
    private final CTOfficeStyleSheet theme;

    @Internal
    public XDDFOfficeStyleSheet(CTOfficeStyleSheet theme) {
        this.theme = theme;
    }

    @Internal
    public static XDDFOfficeStyleSheet of(CTOfficeStyleSheet theme) {
        return theme == null ? null : new XDDFOfficeStyleSheet(theme);
    }

    @Internal
    public CTOfficeStyleSheet getXmlObject() {
        return theme;
    }

    public String getName() {
        return theme.getName();
    }

    public void setName(String name) {
        theme.setName(name);
    }

    public XDDFThemeElements getThemeElements() {
        return XDDFThemeElements.of(theme.getThemeElements());
    }

    public XDDFThemeElements getOrCreateThemeElements() {
        return XDDFThemeElements.of(
            theme.getThemeElements() == null ? theme.addNewThemeElements() : theme.getThemeElements());
    }

    public void save(OutputStream out, XmlOptions options) throws IOException {
        theme.save(out, options);
    }
}
