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
import org.openxmlformats.schemas.drawingml.x2006.main.CTEffectList;
import org.openxmlformats.schemas.drawingml.x2006.main.CTFillOverlayEffect;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPresetShadowEffect;

@Beta
public class XDDFEffectList {
    private CTEffectList list;

    @Internal
    public XDDFEffectList(CTEffectList list) {
        this.list = list;
    }

    @Internal
    public CTEffectList getXmlObject() {
        return list;
    }

    public XDDFFillOverlayEffect getFillOverlay() {
        return list.isSetFillOverlay() ? new XDDFFillOverlayEffect(list.getFillOverlay()) : null;
    }

    public XDDFFillOverlayEffect getOrCreateFillOverlay() {
        CTFillOverlayEffect effect = list.isSetFillOverlay() ? list.getFillOverlay() : list.addNewFillOverlay();
        return new XDDFFillOverlayEffect(effect);
    }

    public void removeFillOverlay() {
        if (list.isSetFillOverlay()) {
            list.unsetFillOverlay();
        }
    }

    public XDDFPresetShadowEffect getPresetShadow() {
        return list.isSetPrstShdw() ? new XDDFPresetShadowEffect(list.getPrstShdw()) : null;
    }

    public XDDFPresetShadowEffect getOrCreatePresetShadow() {
        CTPresetShadowEffect effect = list.isSetPrstShdw() ? list.getPrstShdw() : list.addNewPrstShdw();
        return new XDDFPresetShadowEffect(effect);
    }

    public void removePresetShadow() {
        if (list.isSetPrstShdw()) {
            list.unsetPrstShdw();
        }
    }

    public XDDFOuterShadowEffect getOuterShadow() {
        return list.isSetOuterShdw() ? new XDDFOuterShadowEffect(list.getOuterShdw()) : null;
    }

    public XDDFOuterShadowEffect getOrCreateOuterShadow() {
        return new XDDFOuterShadowEffect(list.isSetOuterShdw() ? list.getOuterShdw() : list.addNewOuterShdw());
    }

    public void removeOuterShadow() {
        if (list.isSetOuterShdw()) {
            list.unsetOuterShdw();
        }
    }
}
