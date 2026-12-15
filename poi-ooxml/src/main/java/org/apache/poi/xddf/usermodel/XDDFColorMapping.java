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
import org.openxmlformats.schemas.drawingml.x2006.main.CTColorMapping;

/**
 * A color mapping of a slide master.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFColorMapping {
    private final CTColorMapping map;

    @Internal
    public XDDFColorMapping(CTColorMapping map) {
        this.map = map;
    }

    @Internal
    public CTColorMapping getXmlObject() {
        return map;
    }

    public ColorSchemeIndex getBackground1() {
        return ColorSchemeIndex.valueOf(map.getBg1());
    }

    public void setBackground1(ColorSchemeIndex index) {
        map.setBg1(index.underlying);
    }

    public ColorSchemeIndex getText1() {
        return ColorSchemeIndex.valueOf(map.getTx1());
    }

    public void setText1(ColorSchemeIndex index) {
        map.setTx1(index.underlying);
    }

    public ColorSchemeIndex getBackground2() {
        return ColorSchemeIndex.valueOf(map.getBg2());
    }

    public void setBackground2(ColorSchemeIndex index) {
        map.setBg2(index.underlying);
    }

    public ColorSchemeIndex getText2() {
        return ColorSchemeIndex.valueOf(map.getTx2());
    }

    public void setText2(ColorSchemeIndex index) {
        map.setTx2(index.underlying);
    }

    public ColorSchemeIndex getAccent1() {
        return ColorSchemeIndex.valueOf(map.getAccent1());
    }

    public void setAccent1(ColorSchemeIndex index) {
        map.setAccent1(index.underlying);
    }

    public ColorSchemeIndex getAccent2() {
        return ColorSchemeIndex.valueOf(map.getAccent2());
    }

    public void setAccent2(ColorSchemeIndex index) {
        map.setAccent2(index.underlying);
    }

    public ColorSchemeIndex getAccent3() {
        return ColorSchemeIndex.valueOf(map.getAccent3());
    }

    public void setAccent3(ColorSchemeIndex index) {
        map.setAccent3(index.underlying);
    }

    public ColorSchemeIndex getAccent4() {
        return ColorSchemeIndex.valueOf(map.getAccent4());
    }

    public void setAccent4(ColorSchemeIndex index) {
        map.setAccent4(index.underlying);
    }

    public ColorSchemeIndex getAccent5() {
        return ColorSchemeIndex.valueOf(map.getAccent5());
    }

    public void setAccent5(ColorSchemeIndex index) {
        map.setAccent5(index.underlying);
    }

    public ColorSchemeIndex getAccent6() {
        return ColorSchemeIndex.valueOf(map.getAccent6());
    }

    public void setAccent6(ColorSchemeIndex index) {
        map.setAccent6(index.underlying);
    }

    public ColorSchemeIndex getHyperlink() {
        return ColorSchemeIndex.valueOf(map.getHlink());
    }

    public void setHyperlink(ColorSchemeIndex index) {
        map.setHlink(index.underlying);
    }

    public ColorSchemeIndex getFollowedHyperlink() {
        return ColorSchemeIndex.valueOf(map.getFolHlink());
    }

    public void setFollowedHyperlink(ColorSchemeIndex index) {
        map.setFolHlink(index.underlying);
    }
}
