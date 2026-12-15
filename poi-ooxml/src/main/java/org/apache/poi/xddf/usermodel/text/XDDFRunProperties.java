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

import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.apache.poi.common.usermodel.fonts.FontGroup;
import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.apache.poi.util.MathUtil;
import org.apache.poi.xddf.usermodel.XDDFColor;
import org.apache.poi.xddf.usermodel.XDDFEffectContainer;
import org.apache.poi.xddf.usermodel.XDDFEffectList;
import org.apache.poi.xddf.usermodel.XDDFExtensionList;
import org.apache.poi.xddf.usermodel.XDDFFillProperties;
import org.apache.poi.xddf.usermodel.XDDFGradientFillProperties;
import org.apache.poi.xddf.usermodel.XDDFGroupFillProperties;
import org.apache.poi.xddf.usermodel.XDDFLineProperties;
import org.apache.poi.xddf.usermodel.XDDFNoFillProperties;
import org.apache.poi.xddf.usermodel.XDDFPatternFillProperties;
import org.apache.poi.xddf.usermodel.XDDFPictureFillProperties;
import org.apache.poi.xddf.usermodel.XDDFSolidFillProperties;
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.drawingml.x2006.main.CTBlipFillProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTGradientFillProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTGroupFillProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTNoFillProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPatternFillProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTSolidColorFillProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextCharacterProperties;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTextFont;

@SuppressWarnings("unused")
@Beta
public class XDDFRunProperties {
    private CTTextCharacterProperties props;

    public XDDFRunProperties() {
        this(CTTextCharacterProperties.Factory.newInstance());
    }

    @Internal
    public XDDFRunProperties(CTTextCharacterProperties properties) {
        this.props = properties;
    }

    @Internal
    protected CTTextCharacterProperties getXmlObject() {
        return props;
    }

    public void setBaseline(Integer value) {
        update(props::isSetBaseline, props::unsetBaseline, props::setBaseline, value);
    }

    public void setDirty(Boolean dirty) {
        update(props::isSetDirty, props::unsetDirty, props::setDirty, dirty);
    }

    public void setSpellError(Boolean error) {
        update(props::isSetErr, props::unsetErr, props::setErr, error);
    }

    public void setNoProof(Boolean noproof) {
        update(props::isSetNoProof, props::unsetNoProof, props::setNoProof, noproof);
    }

    public void setNormalizeHeights(Boolean normalize) {
        update(props::isSetNormalizeH, props::unsetNormalizeH, props::setNormalizeH, normalize);
    }

    public void setKumimoji(Boolean kumimoji) {
        update(props::isSetKumimoji, props::unsetKumimoji, props::setKumimoji, kumimoji);
    }

    public void setBold(Boolean bold) {
        update(props::isSetB, props::unsetB, props::setB, bold);
    }

    public void setItalic(Boolean italic) {
        update(props::isSetI, props::unsetI, props::setI, italic);
    }

    public void setFontSize(Double size) {
        if (size != null && (size < 1 || 400 < size)) {
            throw new IllegalArgumentException("Minimum inclusive = 1. Maximum inclusive = 400, but was: " + size);
        }

        update(props::isSetSz, props::unsetSz, props::setSz, size == null ? null : MathUtil.safeDoubleToInt(100 * size));
    }

    public void setFillProperties(XDDFFillProperties properties) {
        // copy before unsetting: the unset disconnects the object if it is the current fill
        XmlObject xml = properties == null ? null : properties.getXmlObject().copy();
        if (props.isSetBlipFill()) {
            props.unsetBlipFill();
        }
        if (props.isSetGradFill()) {
            props.unsetGradFill();
        }
        if (props.isSetGrpFill()) {
            props.unsetGrpFill();
        }
        if (props.isSetNoFill()) {
            props.unsetNoFill();
        }
        if (props.isSetPattFill()) {
            props.unsetPattFill();
        }
        if (props.isSetSolidFill()) {
            props.unsetSolidFill();
        }
        if (properties == null) {
            return;
        }
        if (properties instanceof XDDFGradientFillProperties) {
            props.setGradFill((CTGradientFillProperties) xml);
        } else if (properties instanceof XDDFGroupFillProperties) {
            props.setGrpFill((CTGroupFillProperties) xml);
        } else if (properties instanceof XDDFNoFillProperties) {
            props.setNoFill((CTNoFillProperties) xml);
        } else if (properties instanceof XDDFPatternFillProperties) {
            props.setPattFill((CTPatternFillProperties) xml);
        } else if (properties instanceof XDDFPictureFillProperties) {
            props.setBlipFill((CTBlipFillProperties) xml);
        } else if (properties instanceof XDDFSolidFillProperties) {
            props.setSolidFill((CTSolidColorFillProperties) xml);
        }
    }

    public void setCharacterKerning(Double kerning) {
        if (kerning != null && (kerning < 0 || 4000 < kerning)) {
            throw new IllegalArgumentException("Minimum inclusive = 0. Maximum inclusive = 4000, but was: " + kerning);
        }

        update(props::isSetKern, props::unsetKern, props::setKern, kerning == null ? null : MathUtil.safeDoubleToInt(100 * kerning));
    }

    public void setCharacterSpacing(Double spacing) {
        if (spacing != null && (spacing < -4000 || 4000 < spacing)) {
            throw new IllegalArgumentException("Minimum inclusive = -4000. Maximum inclusive = 4000, but was: " + spacing);
        }

        update(props::isSetSpc, props::unsetSpc, props::setSpc, (spacing == null || spacing == 0.0) ? null : MathUtil.safeDoubleToInt(100 * spacing));
    }

    /**
     * Sets the typeface of the font for the given font group.
     *
     * @param group the font group
     * @param typeface the typeface, a {@code null} value unsets the font for the group
     * @since 6.1.0
     */
    public void setFont(FontGroup group, String typeface) {
        Objects.requireNonNull(group, "group");
        if (typeface == null) {
            unsetFont(group);
        } else {
            getOrCreateFont(group).setTypeface(typeface);
        }
    }

    /**
     * Unsets the font for the given font group.
     *
     * @param group the font group
     * @since 6.1.0
     */
    public void unsetFont(FontGroup group) {
        Objects.requireNonNull(group, "group");
        switch (group) {
        case COMPLEX_SCRIPT:
            if (props.isSetCs()) {
                props.unsetCs();
            }
            break;
        case EAST_ASIAN:
            if (props.isSetEa()) {
                props.unsetEa();
            }
            break;
        case LATIN:
            if (props.isSetLatin()) {
                props.unsetLatin();
            }
            break;
        case SYMBOL:
            if (props.isSetSym()) {
                props.unsetSym();
            }
            break;
        }
    }

    /**
     * Returns the font for the given font group, creating it if necessary.
     *
     * @param group the font group
     * @return the font xml object
     * @since 6.1.0
     */
    @Internal
    public CTTextFont getOrCreateFont(FontGroup group) {
        Objects.requireNonNull(group, "group");
        return switch (group) {
            case COMPLEX_SCRIPT -> props.isSetCs() ? props.getCs() : props.addNewCs();
            case EAST_ASIAN -> props.isSetEa() ? props.getEa() : props.addNewEa();
            case LATIN -> props.isSetLatin() ? props.getLatin() : props.addNewLatin();
            case SYMBOL -> props.isSetSym() ? props.getSym() : props.addNewSym();
        };
    }

    public void setUnderline(UnderlineType underline) {
        update(props::isSetU, props::unsetU, props::setU, underline == null ? null : underline.underlying);
    }

    /**
     * @since 6.1.0
     */
    public void setStrikethrough(StrikeType strike) {
        update(props::isSetStrike, props::unsetStrike, props::setStrike, strike == null ? null : strike.underlying);
    }

    /**
     * @since 6.1.0
     */
    public void setCapitals(CapitalsType caps) {
        update(props::isSetCap, props::unsetCap, props::setCap, caps == null ? null : caps.underlying);
    }

    public void setHyperlink(XDDFHyperlink link) {
        update(props::isSetHlinkClick, props::unsetHlinkClick, props::setHlinkClick, link == null ? null : link.getXmlObject());
    }

    public void setMouseOver(XDDFHyperlink link) {
        update(props::isSetHlinkMouseOver, props::unsetHlinkMouseOver, props::setHlinkMouseOver, link == null ? null : link.getXmlObject());
    }

    public void setLanguage(Locale lang) {
        update(props::isSetLang, props::unsetLang, props::setLang, lang == null ? null : lang.toLanguageTag());
    }

    public void setAlternativeLanguage(Locale lang) {
        update(props::isSetAltLang, props::unsetAltLang, props::setAltLang, lang == null ? null : lang.toLanguageTag());
    }

    public void setHighlight(XDDFColor color) {
        update(props::isSetHighlight, props::unsetHighlight, props::setHighlight, color == null ? null : color.getColorContainer());
    }

    public void setLineProperties(XDDFLineProperties properties) {
        update(props::isSetLn, props::unsetLn, props::setLn, properties == null ? null : properties.getXmlObject());
    }

    public void setBookmark(String bookmark) {
        update(props::isSetBmk, props::unsetBmk, props::setBmk, bookmark);
    }

    public XDDFExtensionList getExtensionList() {
        if (props.isSetExtLst()) {
            return new XDDFExtensionList(props.getExtLst());
        } else {
            return null;
        }
    }

    public void setExtensionList(XDDFExtensionList list) {
        update(props::isSetExtLst, props::unsetExtLst, props::setExtLst, list == null ? null : list.getXmlObject());
    }

    public XDDFEffectContainer getEffectContainer() {
        if (props.isSetEffectDag()) {
            return new XDDFEffectContainer(props.getEffectDag());
        } else {
            return null;
        }
    }

    public void setEffectContainer(XDDFEffectContainer container) {
        update(props::isSetEffectDag, props::unsetEffectDag, props::setEffectDag, container == null ? null : container.getXmlObject());
    }

    public XDDFEffectList getEffectList() {
        if (props.isSetEffectLst()) {
            return new XDDFEffectList(props.getEffectLst());
        } else {
            return null;
        }
    }

    public void setEffectList(XDDFEffectList list) {
        update(props::isSetEffectLst, props::unsetEffectLst, props::setEffectLst, list == null ? null : list.getXmlObject());
    }

    private static <T> void update(Supplier<Boolean> isSet, Runnable unset, Consumer<T> setter, T val) {
        if (val != null) {
            setter.accept(val);
        } else if (isSet.get()) {
            unset.run();
        }
    }
}
