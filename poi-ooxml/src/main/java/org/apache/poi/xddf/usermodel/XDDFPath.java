/*
 *  ====================================================================
 *    Licensed to the Apache Software Foundation (ASF) under one or more
 *    contributor license agreements.  See the NOTICE file distributed with
 *    this work for additional information regarding copyright ownership.
 *    The ASF licenses this file to You under the Apache License, Version 2.0
 *    (the "License"); you may not use this file except in compliance with
 *    the License.  You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 * ====================================================================
 */

package org.apache.poi.xddf.usermodel;

import org.apache.poi.util.Beta;
import org.apache.poi.util.Internal;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPath2D;

@Beta
public class XDDFPath {
    private CTPath2D path;

    @Internal
    protected XDDFPath(CTPath2D path) {
        this.path = path;
    }

    @Internal
    public CTPath2D getXmlObject() {
        return path;
    }

    public PathFillMode getFill() {
        if (path.isSetFill()) {
            return PathFillMode.valueOf(path.getFill());
        } else {
            return null;
        }
    }

    public void setFill(PathFillMode fill) {
        if (fill == null) {
            if (path.isSetFill()) {
                path.unsetFill();
            }
        } else {
            path.setFill(fill.underlying);
        }
    }
}
