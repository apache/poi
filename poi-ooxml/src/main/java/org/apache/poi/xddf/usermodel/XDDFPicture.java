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

import org.apache.poi.ooxml.util.POIXMLUnits;
import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.openxmlformats.schemas.drawingml.x2006.main.CTBlip;

@Beta
public class XDDFPicture {
    private CTBlip blip;

    @Internal
    public XDDFPicture(CTBlip blip) {
        this.blip = blip;
    }

    @Internal
    public CTBlip getXmlObject() {
        return blip;
    }

    /**
     * @since 6.1.0
     */
    public XDDFExtensionList getExtensionList() {
        return blip.isSetExtLst() ? new XDDFExtensionList(blip.getExtLst()) : null;
    }

    /**
     * @since 6.1.0
     */
    public XDDFExtensionList getOrCreateExtensionList() {
        return new XDDFExtensionList(blip.isSetExtLst() ? blip.getExtLst() : blip.addNewExtLst());
    }

    /**
     * @since 6.1.0
     */
    public Integer getAlpha() {
        return blip.sizeOfAlphaModFixArray() > 0
            ? POIXMLUnits.parsePercent(blip.getAlphaModFixArray(0).xgetAmt())
            : null;
    }

    /**
     * @since 6.1.0
     */
    public List<XDDFDuotoneEffect> getDuotoneEffects() {
        return Arrays.stream(blip.getDuotoneArray())
            .map(XDDFDuotoneEffect::new)
            .toList();
    }

    /**
     * @since 6.1.0
     */
    public String getEmbedId() {
        return blip.isSetEmbed() ? blip.getEmbed() : null;
    }

    /**
     * @since 6.1.0
     */
    public void setEmbedId(String embedId) {
        if (embedId == null) {
            if (blip.isSetEmbed()) {
                blip.unsetEmbed();
            }
        } else {
            blip.setEmbed(embedId);
        }
    }

    /**
     * @since 6.1.0
     */
    public String getLinkId() {
        return blip.isSetLink() ? blip.getLink() : null;
    }

    /**
     * @since 6.1.0
     */
    public void setLinkId(String linkId) {
        if (linkId == null) {
            if (blip.isSetLink()) {
                blip.unsetLink();
            }
        } else {
            blip.setLink(linkId);
        }
    }

    /**
     * @since 6.1.0
     */
    public BlipCompression getCompression() {
        if (blip.isSetCstate()) {
            return BlipCompression.valueOf(blip.getCstate());
        } else {
            return null;
        }
    }

    /**
     * @since 6.1.0
     */
    public void setCompression(BlipCompression compression) {
        if (compression == null) {
            if (blip.isSetCstate()) {
                blip.unsetCstate();
            }
        } else {
            blip.setCstate(compression.underlying);
        }
    }
}
