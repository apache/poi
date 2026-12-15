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
import org.openxmlformats.schemas.drawingml.x2006.main.CTBlendEffect;
import org.openxmlformats.schemas.drawingml.x2006.main.CTEffectContainer;

/**
 * A blend effect.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFBlendEffect {
    private final CTBlendEffect effect;

    @Internal
    public XDDFBlendEffect(CTBlendEffect effect) {
        this.effect = effect;
    }

    @Internal
    public CTBlendEffect getXmlObject() {
        return effect;
    }

    public BlendMode getBlendMode() {
        return BlendMode.valueOf(effect.getBlend());
    }

    public void setBlendMode(BlendMode mode) {
        effect.setBlend(mode.underlying);
    }

    public XDDFEffectContainer getContainer() {
        CTEffectContainer container = effect.getCont();
        return container == null ? null : new XDDFEffectContainer(container);
    }

    public XDDFEffectContainer getOrCreateContainer() {
        CTEffectContainer container = effect.getCont();
        if (container == null) {
            container = effect.addNewCont();
        }
        return new XDDFEffectContainer(container);
    }
}
