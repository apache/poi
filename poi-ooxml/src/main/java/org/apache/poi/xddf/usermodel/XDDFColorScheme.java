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
import org.openxmlformats.schemas.drawingml.x2006.main.CTColor;
import org.openxmlformats.schemas.drawingml.x2006.main.CTColorScheme;

/**
 * The color scheme of a theme.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFColorScheme {
    private final CTColorScheme scheme;

    @Internal
    public XDDFColorScheme(CTColorScheme scheme) {
        this.scheme = scheme;
    }

    @Internal
    public static XDDFColorScheme of(CTColorScheme scheme) {
        return scheme == null ? null : new XDDFColorScheme(scheme);
    }

    @Internal
    public CTColorScheme getXmlObject() {
        return scheme;
    }

    public XDDFColor getColor(ColorSchemeIndex index) {
        CTColor color = getColorContainer(index);
        return color == null ? null : XDDFColor.forColorContainer(color);
    }

    public XDDFColor getColor(String name) {
        return getColor(ColorSchemeIndex.fromOoxmlName(name));
    }

    @Internal
    public CTColor getColorContainer(ColorSchemeIndex index) {
        if (index == null) {
            return null;
        }
        return switch (index) {
            case DARK_1 -> scheme.getDk1();
            case LIGHT_1 -> scheme.getLt1();
            case DARK_2 -> scheme.getDk2();
            case LIGHT_2 -> scheme.getLt2();
            case ACCENT_1 -> scheme.getAccent1();
            case ACCENT_2 -> scheme.getAccent2();
            case ACCENT_3 -> scheme.getAccent3();
            case ACCENT_4 -> scheme.getAccent4();
            case ACCENT_5 -> scheme.getAccent5();
            case ACCENT_6 -> scheme.getAccent6();
            case LINK -> scheme.getHlink();
            case FOLLOWED_LINK -> scheme.getFolHlink();
        };
    }

    public XDDFColor getOrCreateColor(ColorSchemeIndex index) {
        if (index == null) {
            return null;
        }
        CTColor color = getColorContainer(index);
        if (color == null) {
            color = switch (index) {
                case DARK_1 -> scheme.addNewDk1();
                case LIGHT_1 -> scheme.addNewLt1();
                case DARK_2 -> scheme.addNewDk2();
                case LIGHT_2 -> scheme.addNewLt2();
                case ACCENT_1 -> scheme.addNewAccent1();
                case ACCENT_2 -> scheme.addNewAccent2();
                case ACCENT_3 -> scheme.addNewAccent3();
                case ACCENT_4 -> scheme.addNewAccent4();
                case ACCENT_5 -> scheme.addNewAccent5();
                case ACCENT_6 -> scheme.addNewAccent6();
                case LINK -> scheme.addNewHlink();
                case FOLLOWED_LINK -> scheme.addNewFolHlink();
            };
        }
        XDDFColor result = XDDFColor.forColorContainer(color);
        if (result == null) {
            // an empty color container has no color choice yet - initialize it,
            // so that the color can be modified via its setter
            color.addNewSrgbClr().setVal(new byte[]{0, 0, 0});
            result = XDDFColor.forColorContainer(color);
        }
        return result;
    }

    public void setColor(ColorSchemeIndex index, XDDFColor color) {
        if (index == null || color == null) {
            return;
        }
        CTColor container = color.getColorContainer();
        switch (index) {
            case DARK_1 -> scheme.setDk1(container);
            case LIGHT_1 -> scheme.setLt1(container);
            case DARK_2 -> scheme.setDk2(container);
            case LIGHT_2 -> scheme.setLt2(container);
            case ACCENT_1 -> scheme.setAccent1(container);
            case ACCENT_2 -> scheme.setAccent2(container);
            case ACCENT_3 -> scheme.setAccent3(container);
            case ACCENT_4 -> scheme.setAccent4(container);
            case ACCENT_5 -> scheme.setAccent5(container);
            case ACCENT_6 -> scheme.setAccent6(container);
            case LINK -> scheme.setHlink(container);
            case FOLLOWED_LINK -> scheme.setFolHlink(container);
        }
    }
}
