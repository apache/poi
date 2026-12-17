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
import org.openxmlformats.schemas.drawingml.x2006.main.CTColorMappingOverride;

/**
 * A color mapping override, as used by slides, layouts and notes.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFColorMappingOverride {
    private final CTColorMappingOverride override;

    @Internal
    public XDDFColorMappingOverride(CTColorMappingOverride override) {
        this.override = override;
    }

    @Internal
    public static XDDFColorMappingOverride of(CTColorMappingOverride override) {
        return override == null ? null : new XDDFColorMappingOverride(override);
    }

    @Internal
    public CTColorMappingOverride getXmlObject() {
        return override;
    }

    public boolean isSetOverrideColorMapping() {
        return override.isSetOverrideClrMapping();
    }

    public XDDFColorMapping getOverrideColorMapping() {
        return override.isSetOverrideClrMapping()
            ? new XDDFColorMapping(override.getOverrideClrMapping())
            : null;
    }

    public XDDFColorMapping getOrCreateOverrideColorMapping() {
        return new XDDFColorMapping(
            override.isSetOverrideClrMapping()
                ? override.getOverrideClrMapping()
                : override.addNewOverrideClrMapping());
    }

    public boolean isSetMasterColorMapping() {
        return override.isSetMasterClrMapping();
    }

    public void unsetMasterColorMapping() {
        if (override.isSetMasterClrMapping()) {
            override.unsetMasterClrMapping();
        }
    }
}
