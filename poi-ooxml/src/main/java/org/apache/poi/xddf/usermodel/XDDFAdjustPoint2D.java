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
import org.openxmlformats.schemas.drawingml.x2006.main.CTAdjPoint2D;

/**
 * A 2D adjust point of a custom geometry.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFAdjustPoint2D {
    private final CTAdjPoint2D point;

    @Internal
    public XDDFAdjustPoint2D(CTAdjPoint2D point) {
        this.point = point;
    }

    @Internal
    public CTAdjPoint2D getXmlObject() {
        return point;
    }

    public String getX() {
        return point.xgetX().getStringValue();
    }

    public void setX(String x) {
        point.setX(x);
    }

    public void setX(long x) {
        point.setX(x);
    }

    public boolean isSetX() {
        return point.xgetX() != null;
    }

    public String getY() {
        return point.xgetY().getStringValue();
    }

    public void setY(String y) {
        point.setY(y);
    }

    public void setY(long y) {
        point.setY(y);
    }

    public boolean isSetY() {
        return point.xgetY() != null;
    }
}
