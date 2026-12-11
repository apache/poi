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
import org.openxmlformats.schemas.drawingml.x2006.main.CTFillOverlayEffect;

@Beta
public class XDDFFillOverlayEffect {
    private final CTFillOverlayEffect effect;

    @Internal
    public XDDFFillOverlayEffect(CTFillOverlayEffect effect) {
        this.effect = effect;
    }

    @Internal
    public CTFillOverlayEffect getXmlObject() {
        return effect;
    }

    public BlendMode getBlendMode() {
        return BlendMode.valueOf(effect.getBlend());
    }

    public void setBlendMode(BlendMode mode) {
        effect.setBlend(mode.underlying);
    }

    public XDDFFillProperties getFillProperties() {
        if (effect.isSetGradFill()) {
            return new XDDFGradientFillProperties(effect.getGradFill());
        } else if (effect.isSetGrpFill()) {
            return new XDDFGroupFillProperties(effect.getGrpFill());
        } else if (effect.isSetNoFill()) {
            return new XDDFNoFillProperties(effect.getNoFill());
        } else if (effect.isSetPattFill()) {
            return new XDDFPatternFillProperties(effect.getPattFill());
        } else if (effect.isSetBlipFill()) {
            return new XDDFPictureFillProperties(effect.getBlipFill());
        } else if (effect.isSetSolidFill()) {
            return new XDDFSolidFillProperties(effect.getSolidFill());
        } else {
            return null;
        }
    }

    public void setFillProperties(XDDFFillProperties properties) {
        if (effect.isSetBlipFill()) {
            effect.unsetBlipFill();
        }
        if (effect.isSetGradFill()) {
            effect.unsetGradFill();
        }
        if (effect.isSetGrpFill()) {
            effect.unsetGrpFill();
        }
        if (effect.isSetNoFill()) {
            effect.unsetNoFill();
        }
        if (effect.isSetPattFill()) {
            effect.unsetPattFill();
        }
        if (effect.isSetSolidFill()) {
            effect.unsetSolidFill();
        }
        if (properties == null) {
            return;
        }
        if (properties instanceof XDDFGradientFillProperties xprops) {
            effect.setGradFill(xprops.getXmlObject());
        } else if (properties instanceof XDDFGroupFillProperties xprops) {
            effect.setGrpFill(xprops.getXmlObject());
        } else if (properties instanceof XDDFNoFillProperties xprops) {
            effect.setNoFill(xprops.getXmlObject());
        } else if (properties instanceof XDDFPatternFillProperties xprops) {
            effect.setPattFill(xprops.getXmlObject());
        } else if (properties instanceof XDDFPictureFillProperties xprops) {
            effect.setBlipFill(xprops.getXmlObject());
        } else if (properties instanceof XDDFSolidFillProperties xprops) {
            effect.setSolidFill(xprops.getXmlObject());
        }
    }
}
