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

import org.apache.poi.sl.draw.geom.ArcToCommandIf;
import org.apache.poi.util.Beta;
import org.apache.poi.util.Removal;
import org.apache.poi.xddf.usermodel.XDDFPathCommand;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2DArcTo;

/**
 * Wrapper / delegate for XmlBeans custom geometry
 *
 * @deprecated use {@link XDDFPathCommand} instead
 */
@Beta
@Deprecated
@Removal(version = "8.0.0")
public class XSLFArcTo extends XDDFPathCommand implements ArcToCommandIf {

    public XSLFArcTo(CTPath2DArcTo arc) {
        super(Type.ARC_TO, arc);
    }

    @Override
    public String getHR() {
        return getHorizontalRadius();
    }

    @Override
    public void setHR(String hr) {
        setHorizontalRadius(hr);
    }

    @Override
    public String getWR() {
        return getVerticalRadius();
    }

    @Override
    public void setWR(String wr) {
        setVerticalRadius(wr);
    }

    @Override
    public String getStAng() {
        return getStartAngle();
    }

    @Override
    public void setStAng(String stAng) {
        setStartAngle(stAng);
    }

    @Override
    public String getSwAng() {
        return getSwingAngle();
    }

    @Override
    public void setSwAng(String swAng) {
        setSwingAngle(swAng);
    }
}
