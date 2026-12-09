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

package org.apache.poi.xslf.draw.geom;

import org.apache.poi.sl.draw.geom.AdjustPointIf;
import org.apache.poi.sl.draw.geom.ConnectionSiteIf;
import org.apache.poi.util.Beta;
import org.apache.poi.util.Removal;
import org.apache.poi.xddf.usermodel.XDDFConnectionSite;
import org.openxmlformats.schemas.drawingml.x2006.main.CTAdjPoint2D;
import org.openxmlformats.schemas.drawingml.x2006.main.CTConnectionSite;

/**
 * Wrapper / delegate for XmlBeans custom geometry
 *
 * @deprecated use {@link XDDFConnectionSite} instead
 */
@Beta
@Deprecated
@Removal(version = "8.0.0")
public class XSLFConnectionSite extends XDDFConnectionSite implements ConnectionSiteIf {

    public XSLFConnectionSite(CTConnectionSite cxn) {
        super(cxn);
    }

    @Override
    public AdjustPointIf getPos() {
        return new XSLFAdjustPoint(getXmlObject().getPos());
    }

    @Override
    public void setPos(AdjustPointIf pos) {
        CTAdjPoint2D p = getXmlObject().getPos();
        if (p == null) {
            p = getXmlObject().addNewPos();
        }
        p.setX(pos.getX());
        p.setY(pos.getY());
    }

    @Override
    public String getAng() {
        return getXmlObject().xgetAng().getStringValue();
    }

    @Override
    public void setAng(String value) {
        getXmlObject().setAng(value);
    }

    @Override
    public boolean isSetAng() {
        return getXmlObject().xgetAng() != null;
    }
}
