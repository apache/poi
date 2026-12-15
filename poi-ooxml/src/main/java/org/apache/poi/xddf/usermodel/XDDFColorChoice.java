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

import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.drawingml.x2006.main.CTFontReference;
import org.openxmlformats.schemas.drawingml.x2006.main.CTHslColor;
import org.openxmlformats.schemas.drawingml.x2006.main.CTOuterShadowEffect;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPresetColor;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPresetShadowEffect;
import org.openxmlformats.schemas.drawingml.x2006.main.CTSRgbColor;
import org.openxmlformats.schemas.drawingml.x2006.main.CTScRgbColor;
import org.openxmlformats.schemas.drawingml.x2006.main.CTSchemeColor;
import org.openxmlformats.schemas.drawingml.x2006.main.CTStyleMatrixReference;
import org.openxmlformats.schemas.drawingml.x2006.main.CTSystemColor;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableStyleTextStyle;

/**
 * Internal helper for schema types that contain an EG_ColorChoice group directly,
 * rather than wrapping it in a CTColor.
 *
 * @since 6.1.0
 */
final class XDDFColorChoice {
    private XDDFColorChoice() {
    }

    static XDDFColor get(CTFontReference fontRef) {
        if (fontRef.isSetHslClr()) {
            return new XDDFColorHsl(fontRef.getHslClr());
        } else if (fontRef.isSetPrstClr()) {
            return new XDDFColorPreset(fontRef.getPrstClr());
        } else if (fontRef.isSetSchemeClr()) {
            return new XDDFColorSchemeBased(fontRef.getSchemeClr());
        } else if (fontRef.isSetScrgbClr()) {
            return new XDDFColorRgbPercent(fontRef.getScrgbClr());
        } else if (fontRef.isSetSrgbClr()) {
            return new XDDFColorRgbBinary(fontRef.getSrgbClr());
        } else if (fontRef.isSetSysClr()) {
            return new XDDFColorSystemDefined(fontRef.getSysClr());
        }
        return null;
    }

    static void set(CTFontReference fontRef, XDDFColor color) {
        // copy before unsetting: the unset disconnects the object if it is the current color
        XmlObject xml = color == null ? null : color.getXmlObject().copy();
        if (fontRef.isSetHslClr()) {
            fontRef.unsetHslClr();
        }
        if (fontRef.isSetPrstClr()) {
            fontRef.unsetPrstClr();
        }
        if (fontRef.isSetSchemeClr()) {
            fontRef.unsetSchemeClr();
        }
        if (fontRef.isSetScrgbClr()) {
            fontRef.unsetScrgbClr();
        }
        if (fontRef.isSetSrgbClr()) {
            fontRef.unsetSrgbClr();
        }
        if (fontRef.isSetSysClr()) {
            fontRef.unsetSysClr();
        }
        if (color == null) {
            return;
        }
        if (color instanceof XDDFColorHsl) {
            fontRef.setHslClr((CTHslColor) xml);
        } else if (color instanceof XDDFColorPreset) {
            fontRef.setPrstClr((CTPresetColor) xml);
        } else if (color instanceof XDDFColorSchemeBased) {
            fontRef.setSchemeClr((CTSchemeColor) xml);
        } else if (color instanceof XDDFColorRgbPercent) {
            fontRef.setScrgbClr((CTScRgbColor) xml);
        } else if (color instanceof XDDFColorRgbBinary) {
            fontRef.setSrgbClr((CTSRgbColor) xml);
        } else if (color instanceof XDDFColorSystemDefined) {
            fontRef.setSysClr((CTSystemColor) xml);
        }
    }

    static XDDFColor get(CTTableStyleTextStyle style) {
        if (style.isSetHslClr()) {
            return new XDDFColorHsl(style.getHslClr());
        } else if (style.isSetPrstClr()) {
            return new XDDFColorPreset(style.getPrstClr());
        } else if (style.isSetSchemeClr()) {
            return new XDDFColorSchemeBased(style.getSchemeClr());
        } else if (style.isSetScrgbClr()) {
            return new XDDFColorRgbPercent(style.getScrgbClr());
        } else if (style.isSetSrgbClr()) {
            return new XDDFColorRgbBinary(style.getSrgbClr());
        } else if (style.isSetSysClr()) {
            return new XDDFColorSystemDefined(style.getSysClr());
        }
        return null;
    }

    static void set(CTTableStyleTextStyle style, XDDFColor color) {
        // copy before unsetting: the unset disconnects the object if it is the current color
        XmlObject xml = color == null ? null : color.getXmlObject().copy();
        if (style.isSetHslClr()) {
            style.unsetHslClr();
        }
        if (style.isSetPrstClr()) {
            style.unsetPrstClr();
        }
        if (style.isSetSchemeClr()) {
            style.unsetSchemeClr();
        }
        if (style.isSetScrgbClr()) {
            style.unsetScrgbClr();
        }
        if (style.isSetSrgbClr()) {
            style.unsetSrgbClr();
        }
        if (style.isSetSysClr()) {
            style.unsetSysClr();
        }
        if (color == null) {
            return;
        }
        if (color instanceof XDDFColorHsl) {
            style.setHslClr((CTHslColor) xml);
        } else if (color instanceof XDDFColorPreset) {
            style.setPrstClr((CTPresetColor) xml);
        } else if (color instanceof XDDFColorSchemeBased) {
            style.setSchemeClr((CTSchemeColor) xml);
        } else if (color instanceof XDDFColorRgbPercent) {
            style.setScrgbClr((CTScRgbColor) xml);
        } else if (color instanceof XDDFColorRgbBinary) {
            style.setSrgbClr((CTSRgbColor) xml);
        } else if (color instanceof XDDFColorSystemDefined) {
            style.setSysClr((CTSystemColor) xml);
        }
    }

    static XDDFColor get(CTOuterShadowEffect effect) {
        if (effect.isSetHslClr()) {
            return new XDDFColorHsl(effect.getHslClr());
        } else if (effect.isSetPrstClr()) {
            return new XDDFColorPreset(effect.getPrstClr());
        } else if (effect.isSetSchemeClr()) {
            return new XDDFColorSchemeBased(effect.getSchemeClr());
        } else if (effect.isSetScrgbClr()) {
            return new XDDFColorRgbPercent(effect.getScrgbClr());
        } else if (effect.isSetSrgbClr()) {
            return new XDDFColorRgbBinary(effect.getSrgbClr());
        } else if (effect.isSetSysClr()) {
            return new XDDFColorSystemDefined(effect.getSysClr());
        }
        return null;
    }

    static void set(CTOuterShadowEffect effect, XDDFColor color) {
        // copy before unsetting: the unset disconnects the object if it is the current color
        XmlObject xml = color == null ? null : color.getXmlObject().copy();
        if (effect.isSetHslClr()) {
            effect.unsetHslClr();
        }
        if (effect.isSetPrstClr()) {
            effect.unsetPrstClr();
        }
        if (effect.isSetSchemeClr()) {
            effect.unsetSchemeClr();
        }
        if (effect.isSetScrgbClr()) {
            effect.unsetScrgbClr();
        }
        if (effect.isSetSrgbClr()) {
            effect.unsetSrgbClr();
        }
        if (effect.isSetSysClr()) {
            effect.unsetSysClr();
        }
        if (color == null) {
            return;
        }
        if (color instanceof XDDFColorHsl) {
            effect.setHslClr((CTHslColor) xml);
        } else if (color instanceof XDDFColorPreset) {
            effect.setPrstClr((CTPresetColor) xml);
        } else if (color instanceof XDDFColorSchemeBased) {
            effect.setSchemeClr((CTSchemeColor) xml);
        } else if (color instanceof XDDFColorRgbPercent) {
            effect.setScrgbClr((CTScRgbColor) xml);
        } else if (color instanceof XDDFColorRgbBinary) {
            effect.setSrgbClr((CTSRgbColor) xml);
        } else if (color instanceof XDDFColorSystemDefined) {
            effect.setSysClr((CTSystemColor) xml);
        }
    }

    static XDDFColor get(CTPresetShadowEffect effect) {
        if (effect.isSetHslClr()) {
            return new XDDFColorHsl(effect.getHslClr());
        } else if (effect.isSetPrstClr()) {
            return new XDDFColorPreset(effect.getPrstClr());
        } else if (effect.isSetSchemeClr()) {
            return new XDDFColorSchemeBased(effect.getSchemeClr());
        } else if (effect.isSetScrgbClr()) {
            return new XDDFColorRgbPercent(effect.getScrgbClr());
        } else if (effect.isSetSrgbClr()) {
            return new XDDFColorRgbBinary(effect.getSrgbClr());
        } else if (effect.isSetSysClr()) {
            return new XDDFColorSystemDefined(effect.getSysClr());
        }
        return null;
    }

    static void set(CTPresetShadowEffect effect, XDDFColor color) {
        // copy before unsetting: the unset disconnects the object if it is the current color
        XmlObject xml = color == null ? null : color.getXmlObject().copy();
        if (effect.isSetHslClr()) {
            effect.unsetHslClr();
        }
        if (effect.isSetPrstClr()) {
            effect.unsetPrstClr();
        }
        if (effect.isSetSchemeClr()) {
            effect.unsetSchemeClr();
        }
        if (effect.isSetScrgbClr()) {
            effect.unsetScrgbClr();
        }
        if (effect.isSetSrgbClr()) {
            effect.unsetSrgbClr();
        }
        if (effect.isSetSysClr()) {
            effect.unsetSysClr();
        }
        if (color == null) {
            return;
        }
        if (color instanceof XDDFColorHsl) {
            effect.setHslClr((CTHslColor) xml);
        } else if (color instanceof XDDFColorPreset) {
            effect.setPrstClr((CTPresetColor) xml);
        } else if (color instanceof XDDFColorSchemeBased) {
            effect.setSchemeClr((CTSchemeColor) xml);
        } else if (color instanceof XDDFColorRgbPercent) {
            effect.setScrgbClr((CTScRgbColor) xml);
        } else if (color instanceof XDDFColorRgbBinary) {
            effect.setSrgbClr((CTSRgbColor) xml);
        } else if (color instanceof XDDFColorSystemDefined) {
            effect.setSysClr((CTSystemColor) xml);
        }
    }

    static XDDFColor get(CTStyleMatrixReference reference) {
        if (reference.isSetHslClr()) {
            return new XDDFColorHsl(reference.getHslClr());
        } else if (reference.isSetPrstClr()) {
            return new XDDFColorPreset(reference.getPrstClr());
        } else if (reference.isSetSchemeClr()) {
            return new XDDFColorSchemeBased(reference.getSchemeClr());
        } else if (reference.isSetScrgbClr()) {
            return new XDDFColorRgbPercent(reference.getScrgbClr());
        } else if (reference.isSetSrgbClr()) {
            return new XDDFColorRgbBinary(reference.getSrgbClr());
        } else if (reference.isSetSysClr()) {
            return new XDDFColorSystemDefined(reference.getSysClr());
        }
        return null;
    }

    static void set(CTStyleMatrixReference reference, XDDFColor color) {
        // copy before unsetting: the unset disconnects the object if it is the current color
        XmlObject xml = color == null ? null : color.getXmlObject().copy();
        if (reference.isSetHslClr()) {
            reference.unsetHslClr();
        }
        if (reference.isSetPrstClr()) {
            reference.unsetPrstClr();
        }
        if (reference.isSetSchemeClr()) {
            reference.unsetSchemeClr();
        }
        if (reference.isSetScrgbClr()) {
            reference.unsetScrgbClr();
        }
        if (reference.isSetSrgbClr()) {
            reference.unsetSrgbClr();
        }
        if (reference.isSetSysClr()) {
            reference.unsetSysClr();
        }
        if (color == null) {
            return;
        }
        if (color instanceof XDDFColorHsl) {
            reference.setHslClr((CTHslColor) xml);
        } else if (color instanceof XDDFColorPreset) {
            reference.setPrstClr((CTPresetColor) xml);
        } else if (color instanceof XDDFColorSchemeBased) {
            reference.setSchemeClr((CTSchemeColor) xml);
        } else if (color instanceof XDDFColorRgbPercent) {
            reference.setScrgbClr((CTScRgbColor) xml);
        } else if (color instanceof XDDFColorRgbBinary) {
            reference.setSrgbClr((CTSRgbColor) xml);
        } else if (color instanceof XDDFColorSystemDefined) {
            reference.setSysClr((CTSystemColor) xml);
        }
    }
}
