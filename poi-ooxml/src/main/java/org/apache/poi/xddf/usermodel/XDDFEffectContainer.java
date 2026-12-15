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

import java.util.Arrays;
import java.util.List;

import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.openxmlformats.schemas.drawingml.x2006.main.CTEffectContainer;

@Beta
public class XDDFEffectContainer {
    private CTEffectContainer container;

    @Internal
    public XDDFEffectContainer(CTEffectContainer container) {
        this.container = container;
    }

    @Internal
    public CTEffectContainer getXmlObject() {
        return container;
    }

    /**
     * @since 6.1.0
     */
    public EffectContainerType getType() {
        if (container.isSetType()) {
            return EffectContainerType.valueOf(container.getType());
        } else {
            return null;
        }
    }

    /**
     * @since 6.1.0
     */
    public void setType(EffectContainerType type) {
        if (type == null) {
            if (container.isSetType()) {
                container.unsetType();
            }
        } else {
            container.setType(type.underlying);
        }
    }

    /**
     * @since 6.1.0
     */
    public List<XDDFBlendEffect> getBlendEffects() {
        return Arrays.stream(container.getBlendArray())
            .map(XDDFBlendEffect::new)
            .toList();
    }

    /**
     * @since 6.1.0
     */
    public XDDFBlendEffect addNewBlend() {
        return new XDDFBlendEffect(container.addNewBlend());
    }

    /**
     * @since 6.1.0
     */
    public void removeBlend(int index) {
        container.removeBlend(index);
    }
}
