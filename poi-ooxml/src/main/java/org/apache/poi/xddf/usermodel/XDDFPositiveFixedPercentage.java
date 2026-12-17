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

import org.apache.poi.ooxml.util.POIXMLUnits;
import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.apache.poi.util.MathUtil;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPositiveFixedPercentage;

/**
 * A positive fixed percentage, e.g. the alpha value of a color.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFPositiveFixedPercentage {
    private final CTPositiveFixedPercentage percentage;

    @Internal
    public XDDFPositiveFixedPercentage(CTPositiveFixedPercentage percentage) {
        this.percentage = percentage;
    }

    @Internal
    public static XDDFPositiveFixedPercentage of(CTPositiveFixedPercentage percentage) {
        return percentage == null ? null : new XDDFPositiveFixedPercentage(percentage);
    }

    @Internal
    public CTPositiveFixedPercentage getXmlObject() {
        return percentage;
    }

    /**
     * @return the value as a fraction between 0 and 1
     */
    public double getValue() {
        return POIXMLUnits.parsePercent(percentage.xgetVal()) / 100_000d;
    }

    /**
     * @param value the value as a fraction between 0 and 1
     */
    public void setValue(double value) {
        percentage.setVal(MathUtil.safeDoubleToInt(Math.rint(value * 100_000d)));
    }
}
