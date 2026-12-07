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
import java.io.InputStream;
import java.io.OutputStream;

import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlOptions;
import org.openxmlformats.schemas.drawingml.x2006.main.ThemeDocument;

/**
 * The document root of a theme part.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFThemeDocument {
    private final ThemeDocument document;

    private XDDFThemeDocument(ThemeDocument document) {
        this.document = document;
    }

    @Internal
    public static XDDFThemeDocument of(ThemeDocument document) {
        return document == null ? null : new XDDFThemeDocument(document);
    }

    public static XDDFThemeDocument newInstance() {
        return new XDDFThemeDocument(ThemeDocument.Factory.newInstance());
    }

    public static XDDFThemeDocument parse(InputStream is, XmlOptions options) throws IOException, XmlException {
        return new XDDFThemeDocument(ThemeDocument.Factory.parse(is, options));
    }

    @Internal
    public ThemeDocument getXmlObject() {
        return document;
    }

    public XDDFOfficeStyleSheet getTheme() {
        return XDDFOfficeStyleSheet.of(document.getTheme());
    }

    public XDDFOfficeStyleSheet getOrCreateTheme() {
        return XDDFOfficeStyleSheet.of(
            document.getTheme() == null ? document.addNewTheme() : document.getTheme());
    }

    public void save(OutputStream out, XmlOptions options) throws IOException {
        document.save(out, options);
    }
}
