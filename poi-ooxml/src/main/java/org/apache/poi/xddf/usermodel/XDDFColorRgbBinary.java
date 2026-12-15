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

import java.awt.Color;
import java.util.Locale;

import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.drawingml.x2006.main.CTColor;
import org.openxmlformats.schemas.drawingml.x2006.main.CTSRgbColor;

@Beta
public class XDDFColorRgbBinary extends XDDFColor {
    private CTSRgbColor color;

    public XDDFColorRgbBinary(byte[] color) {
        this(CTSRgbColor.Factory.newInstance(), CTColor.Factory.newInstance());
        setValue(color);
        container.setSrgbClr(this.color);
    }

    @Internal
    protected XDDFColorRgbBinary(CTSRgbColor color) {
        this(color, null);
    }

    @Internal
    protected XDDFColorRgbBinary(CTSRgbColor color, CTColor container) {
        super(container);
        this.color = color;
    }

    @Override
    @Internal
    protected XmlObject getXmlObject() {
        return color;
    }

    public byte[] getValue() {
        return color.getVal();
    }

    public void setValue(byte[] value) {
        color.setVal(value);
    }

    public String toRGBHex() {
        StringBuilder sb = new StringBuilder(8);
        for (byte b: getValue()) {
            sb.append(String.format(Locale.ROOT, "%02X", b));
        }
        return sb.toString().toUpperCase(Locale.ROOT);
    }

    /**
     * @since 6.1.0
     */
    public Color toAWTColor() {
        byte[] rgb = getValue();
        if (rgb == null) {
            return null;
        }
        final Color awtColor;
        if (rgb.length == 3) {
            awtColor = new Color(0xFF & rgb[0], 0xFF & rgb[1], 0xFF & rgb[2]);
        } else {
            return new Color(0xFF & rgb[1], 0xFF & rgb[2], 0xFF & rgb[3], 0xFF & rgb[0]);
        }
        if (color.sizeOfAlphaArray() == 0) {
            return awtColor;
        }
        // apply the alpha transforms, DrawingML stores them as a fraction between 0 and 1
        double alpha = 1.0;
        for (var percentage : color.getAlphaArray()) {
            alpha *= XDDFPositiveFixedPercentage.of(percentage).getValue();
        }
        return new Color(awtColor.getRed(), awtColor.getGreen(), awtColor.getBlue(),
            Math.max(0, Math.min(255, (int) Math.round(alpha * 255d))));
    }
}
