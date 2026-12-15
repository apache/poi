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

package org.apache.poi.xddf.usermodel.text;

import java.util.Objects;

import org.apache.poi.common.usermodel.fonts.FontCharset;
import org.apache.poi.common.usermodel.fonts.FontFamily;
import org.apache.poi.common.usermodel.fonts.FontGroup;
import org.apache.poi.common.usermodel.fonts.FontPitch;
import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextFont;

@Beta
public class XDDFFont {
    /**
     * By default, Microsoft Office Excel 2007 uses the Calibri font in font size 11
     */
    public static final String DEFAULT_FONT_NAME = "Calibri";
    /**
     * By default, Microsoft Office Excel 2007 uses the Calibri font in font size 11
     */
    public static final short DEFAULT_FONT_SIZE = 11;

    private final FontGroup group;
    private final CTTextFont font;

    public XDDFFont(FontGroup group, String typeface, Byte charset, Byte pitch, byte[] panose) {
        this(group, CTTextFont.Factory.newInstance());
        setTypeface(typeface);
        setCharset(charset);
        setPitchFamily(pitch);
        setPanose(panose);
    }

    @Internal
    protected XDDFFont(FontGroup group, CTTextFont font) {
        this.group = Objects.requireNonNull(group, "group");
        this.font = Objects.requireNonNull(font, "font");
    }

    @Internal
    protected CTTextFont getXmlObject() {
        return font;
    }

    public FontGroup getGroup() {
        return group;
    }

    public String getTypeface() {
        return font.getTypeface();
    }

    /**
     * Sets the typeface of this font.
     *
     * @param typeface the typeface, a {@code null} value resets it to an empty string
     * @since 6.1.0
     */
    public void setTypeface(String typeface) {
        font.setTypeface(typeface == null ? "" : typeface);
    }

    public Byte getCharset() {
        if (font.isSetCharset()) {
            return font.getCharset();
        } else {
            return null;
        }
    }

    /**
     * Sets the charset of this font.
     *
     * @param charset the charset, a {@code null} value unsets it
     * @since 6.1.0
     */
    public void setCharset(Byte charset) {
        if (charset == null) {
            if (font.isSetCharset()) {
                font.unsetCharset();
            }
        } else {
            font.setCharset(charset);
        }
    }

    /**
     * Sets the charset of this font.
     *
     * @param charset the charset, a {@code null} value unsets it
     * @since 6.1.0
     */
    public void setCharset(FontCharset charset) {
        setCharset(charset == null ? null : (byte) charset.getNativeId());
    }

    public Byte getPitchFamily() {
        if (font.isSetPitchFamily()) {
            return font.getPitchFamily();
        } else {
            return null;
        }
    }

    /**
     * Sets the combined pitch and family of this font.
     *
     * @param pitch the combined pitch and family, a {@code null} value unsets it
     * @since 6.1.0
     */
    public void setPitchFamily(Byte pitch) {
        if (pitch == null) {
            if (font.isSetPitchFamily()) {
                font.unsetPitchFamily();
            }
        } else {
            font.setPitchFamily(pitch);
        }
    }

    /**
     * Sets the pitch of this font, keeping the family if it is already set.
     *
     * @param pitch the pitch, a {@code null} value resets it to the default pitch
     * @since 6.1.0
     */
    public void setPitch(FontPitch pitch) {
        if (pitch == null && !font.isSetPitchFamily()) {
            return;
        }
        FontFamily family = (font.isSetPitchFamily())
            ? FontFamily.valueOfPitchFamily(font.getPitchFamily())
            : FontFamily.FF_SWISS;
        font.setPitchFamily(FontPitch.getNativeId(pitch != null ? pitch : FontPitch.VARIABLE, family));
    }

    /**
     * Sets the family of this font, keeping the pitch if it is already set.
     *
     * @param family the family, a {@code null} value resets it to the default family
     * @since 6.1.0
     */
    public void setFamily(FontFamily family) {
        if (family == null && !font.isSetPitchFamily()) {
            return;
        }
        FontPitch pitch = (font.isSetPitchFamily())
            ? FontPitch.valueOfPitchFamily(font.getPitchFamily())
            : FontPitch.VARIABLE;
        font.setPitchFamily(FontPitch.getNativeId(pitch, family != null ? family : FontFamily.FF_SWISS));
    }

    public byte[] getPanose() {
        if (font.isSetPanose()) {
            return font.getPanose();
        } else {
            return null;
        }
    }

    /**
     * Sets the panose info of this font.
     *
     * @param panose the panose bytes, a {@code null} or empty value unsets it
     * @since 6.1.0
     */
    public void setPanose(byte[] panose) {
        if (panose == null || panose.length == 0) {
            if (font.isSetPanose()) {
                font.unsetPanose();
            }
        } else {
            font.setPanose(panose);
        }
    }
}
