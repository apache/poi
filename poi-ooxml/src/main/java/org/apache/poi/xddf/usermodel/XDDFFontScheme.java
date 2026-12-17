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
import org.openxmlformats.schemas.drawingml.x2006.main.CTFontScheme;

/**
 * The font scheme of a theme.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFFontScheme {
    private final CTFontScheme scheme;

    @Internal
    public XDDFFontScheme(CTFontScheme scheme) {
        this.scheme = scheme;
    }

    @Internal
    public static XDDFFontScheme of(CTFontScheme scheme) {
        return scheme == null ? null : new XDDFFontScheme(scheme);
    }

    @Internal
    public CTFontScheme getXmlObject() {
        return scheme;
    }

    public String getName() {
        return scheme.getName();
    }

    public void setName(String name) {
        scheme.setName(name);
    }

    public XDDFFontCollection getMajorFont() {
        return XDDFFontCollection.of(scheme.getMajorFont());
    }

    public XDDFFontCollection getOrCreateMajorFont() {
        return XDDFFontCollection.of(
            scheme.getMajorFont() == null ? scheme.addNewMajorFont() : scheme.getMajorFont());
    }

    public XDDFFontCollection getMinorFont() {
        return XDDFFontCollection.of(scheme.getMinorFont());
    }

    public XDDFFontCollection getOrCreateMinorFont() {
        return XDDFFontCollection.of(
            scheme.getMinorFont() == null ? scheme.addNewMinorFont() : scheme.getMinorFont());
    }
}
