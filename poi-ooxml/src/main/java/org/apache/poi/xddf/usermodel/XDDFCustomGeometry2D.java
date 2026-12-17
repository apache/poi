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
import java.util.Collections;
import java.util.List;

import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.openxmlformats.schemas.drawingml.x2006.main.CTCustomGeometry2D;

@Beta
public class XDDFCustomGeometry2D {
    private CTCustomGeometry2D geometry;

    protected XDDFCustomGeometry2D(CTCustomGeometry2D geometry) {
        this.geometry = geometry;
    }

    /**
     * @since 6.1.0
     */
    @Internal
    public static XDDFCustomGeometry2D of(CTCustomGeometry2D geometry) {
        return geometry == null ? null : new XDDFCustomGeometry2D(geometry);
    }

    @Internal
    protected CTCustomGeometry2D getXmlObject() {
        return geometry;
    }

    public XDDFGeometryRectangle getRectangle() {
        if (geometry.isSetRect()) {
            return new XDDFGeometryRectangle(geometry.getRect());
        } else {
            return null;
        }
    }

    public void setRectangle(XDDFGeometryRectangle rectangle) {
        if (rectangle == null) {
            if (geometry.isSetRect()) {
                geometry.unsetRect();
            }
        } else {
            geometry.setRect(rectangle.getXmlObject());
        }
    }

    public XDDFAdjustHandlePolar addPolarAdjustHandle() {
        if (!geometry.isSetAhLst()) {
            geometry.addNewAhLst();
        }
        return new XDDFAdjustHandlePolar(geometry.getAhLst().addNewAhPolar());
    }

    public XDDFAdjustHandlePolar insertPolarAdjustHandle(int index) {
        if (!geometry.isSetAhLst()) {
            geometry.addNewAhLst();
        }
        return new XDDFAdjustHandlePolar(geometry.getAhLst().insertNewAhPolar(index));
    }

    public void removePolarAdjustHandle(int index) {
        if (geometry.isSetAhLst()) {
            geometry.getAhLst().removeAhPolar(index);
        }
    }

    public XDDFAdjustHandlePolar getPolarAdjustHandle(int index) {
        if (geometry.isSetAhLst()) {
            return new XDDFAdjustHandlePolar(geometry.getAhLst().getAhPolarArray(index));
        } else {
            return null;
        }
    }

    public List<XDDFAdjustHandlePolar> getPolarAdjustHandles() {
        if (geometry.isSetAhLst()) {
            return Collections.unmodifiableList(Arrays.stream(geometry
                .getAhLst()
                .getAhPolarArray())
                .map(guide -> new XDDFAdjustHandlePolar(guide))
                .toList());
        } else {
            return Collections.emptyList();
        }
    }

    public XDDFAdjustHandleXY addXYAdjustHandle() {
        if (!geometry.isSetAhLst()) {
            geometry.addNewAhLst();
        }
        return new XDDFAdjustHandleXY(geometry.getAhLst().addNewAhXY());
    }

    public XDDFAdjustHandleXY insertXYAdjustHandle(int index) {
        if (!geometry.isSetAhLst()) {
            geometry.addNewAhLst();
        }
        return new XDDFAdjustHandleXY(geometry.getAhLst().insertNewAhXY(index));
    }

    public void removeXYAdjustHandle(int index) {
        if (geometry.isSetAhLst()) {
            geometry.getAhLst().removeAhXY(index);
        }
    }

    public XDDFAdjustHandleXY getXYAdjustHandle(int index) {
        if (geometry.isSetAhLst()) {
            return new XDDFAdjustHandleXY(geometry.getAhLst().getAhXYArray(index));
        } else {
            return null;
        }
    }

    public List<XDDFAdjustHandleXY> getXYAdjustHandles() {
        if (geometry.isSetAhLst()) {
            return Collections.unmodifiableList(Arrays.stream(geometry
                .getAhLst()
                .getAhXYArray())
                .map(guide -> new XDDFAdjustHandleXY(guide))
                .toList());
        } else {
            return Collections.emptyList();
        }
    }

    public XDDFGeometryGuide addAdjustValue() {
        if (!geometry.isSetAvLst()) {
            geometry.addNewAvLst();
        }
        return new XDDFGeometryGuide(geometry.getAvLst().addNewGd());
    }

    public XDDFGeometryGuide insertAdjustValue(int index) {
        if (!geometry.isSetAvLst()) {
            geometry.addNewAvLst();
        }
        return new XDDFGeometryGuide(geometry.getAvLst().insertNewGd(index));
    }

    public void removeAdjustValue(int index) {
        if (geometry.isSetAvLst()) {
            geometry.getAvLst().removeGd(index);
        }
    }

    public XDDFGeometryGuide getAdjustValue(int index) {
        if (geometry.isSetAvLst()) {
            return new XDDFGeometryGuide(geometry.getAvLst().getGdArray(index));
        } else {
            return null;
        }
    }

    public List<XDDFGeometryGuide> getAdjustValues() {
        if (geometry.isSetAvLst()) {
            return Collections.unmodifiableList(Arrays.stream(geometry
                .getAvLst()
                .getGdArray())
                .map(guide -> new XDDFGeometryGuide(guide))
                .toList());
        } else {
            return Collections.emptyList();
        }
    }

    public XDDFConnectionSite addConnectionSite() {
        if (!geometry.isSetCxnLst()) {
            geometry.addNewCxnLst();
        }
        return new XDDFConnectionSite(geometry.getCxnLst().addNewCxn());
    }

    public XDDFConnectionSite insertConnectionSite(int index) {
        if (!geometry.isSetCxnLst()) {
            geometry.addNewCxnLst();
        }
        return new XDDFConnectionSite(geometry.getCxnLst().insertNewCxn(index));
    }

    public void removeConnectionSite(int index) {
        if (geometry.isSetCxnLst()) {
            geometry.getCxnLst().removeCxn(index);
        }
    }

    public XDDFConnectionSite getConnectionSite(int index) {
        if (geometry.isSetCxnLst()) {
            return new XDDFConnectionSite(geometry.getCxnLst().getCxnArray(index));
        } else {
            return null;
        }
    }

    public List<XDDFConnectionSite> getConnectionSites() {
        if (geometry.isSetCxnLst()) {
            return Collections.unmodifiableList(Arrays.stream(geometry
                .getCxnLst()
                .getCxnArray())
                .map(guide -> new XDDFConnectionSite(guide))
                .toList());
        } else {
            return Collections.emptyList();
        }
    }

    public XDDFGeometryGuide addGuide() {
        if (!geometry.isSetGdLst()) {
            geometry.addNewGdLst();
        }
        return new XDDFGeometryGuide(geometry.getGdLst().addNewGd());
    }

    public XDDFGeometryGuide insertGuide(int index) {
        if (!geometry.isSetGdLst()) {
            geometry.addNewGdLst();
        }
        return new XDDFGeometryGuide(geometry.getGdLst().insertNewGd(index));
    }

    public void removeGuide(int index) {
        if (geometry.isSetGdLst()) {
            geometry.getGdLst().removeGd(index);
        }
    }

    public XDDFGeometryGuide getGuide(int index) {
        if (geometry.isSetGdLst()) {
            return new XDDFGeometryGuide(geometry.getGdLst().getGdArray(index));
        } else {
            return null;
        }
    }

    public List<XDDFGeometryGuide> getGuides() {
        if (geometry.isSetGdLst()) {
            return Collections.unmodifiableList(Arrays.stream(geometry
                .getGdLst()
                .getGdArray())
                .map(guide -> new XDDFGeometryGuide(guide))
                .toList());
        } else {
            return Collections.emptyList();
        }
    }

    public XDDFPath addNewPath() {
        if (geometry.getPathLst() == null) {
            geometry.addNewPathLst();
        }
        return new XDDFPath(geometry.getPathLst().addNewPath());
    }

    public XDDFPath insertNewPath(int index) {
        if (geometry.getPathLst() == null) {
            geometry.addNewPathLst();
        }
        return new XDDFPath(geometry.getPathLst().insertNewPath(index));
    }

    public void removePath(int index) {
        if (geometry.getPathLst() != null) {
            geometry.getPathLst().removePath(index);
        }
    }

    public XDDFPath getPath(int index) {
        return geometry.getPathLst() != null ? new XDDFPath(geometry.getPathLst().getPathArray(index)) : null;
    }

    public List<XDDFPath> getPaths() {
        if (geometry.getPathLst() == null) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(Arrays.stream(geometry
            .getPathLst()
            .getPathArray())
            .map(ds -> new XDDFPath(ds))
            .toList());
    }
}
