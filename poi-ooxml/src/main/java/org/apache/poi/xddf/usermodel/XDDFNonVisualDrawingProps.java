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
import org.apache.xmlbeans.XmlObject;
import org.openxmlformats.schemas.drawingml.x2006.main.CTHyperlink;
import org.openxmlformats.schemas.drawingml.x2006.main.CTNonVisualDrawingProps;

/**
 * The non-visual properties of a drawing element.
 *
 * @since 6.1.0
 */
@Beta
public class XDDFNonVisualDrawingProps {
    private final CTNonVisualDrawingProps props;

    @Internal
    public XDDFNonVisualDrawingProps(CTNonVisualDrawingProps props) {
        this.props = props;
    }

    @Internal
    public static XDDFNonVisualDrawingProps of(CTNonVisualDrawingProps props) {
        return props == null ? null : new XDDFNonVisualDrawingProps(props);
    }

    @Internal
    public static XDDFNonVisualDrawingProps of(XmlObject object) {
        return object instanceof CTNonVisualDrawingProps props ? new XDDFNonVisualDrawingProps(props) : null;
    }

    @Internal
    public CTNonVisualDrawingProps getXmlObject() {
        return props;
    }

    public long getId() {
        return props.getId();
    }

    public void setId(long id) {
        props.setId(id);
    }

    public String getName() {
        return props.getName();
    }

    public void setName(String name) {
        props.setName(name);
    }

    public String getDescription() {
        return props.isSetDescr() ? props.getDescr() : null;
    }

    public void setDescription(String description) {
        if (description == null) {
            if (props.isSetDescr()) {
                props.unsetDescr();
            }
        } else {
            props.setDescr(description);
        }
    }

    public Boolean isHidden() {
        return props.isSetHidden() ? props.getHidden() : null;
    }

    public void setHidden(Boolean hidden) {
        if (hidden == null) {
            if (props.isSetHidden()) {
                props.unsetHidden();
            }
        } else {
            props.setHidden(hidden);
        }
    }

    public String getTitle() {
        return props.isSetTitle() ? props.getTitle() : null;
    }

    public void setTitle(String title) {
        if (title == null) {
            if (props.isSetTitle()) {
                props.unsetTitle();
            }
        } else {
            props.setTitle(title);
        }
    }

    public XDDFExtensionList getExtensionList() {
        return props.isSetExtLst() ? new XDDFExtensionList(props.getExtLst()) : null;
    }

    public XDDFExtensionList getOrCreateExtensionList() {
        return new XDDFExtensionList(
            props.isSetExtLst() ? props.getExtLst() : props.addNewExtLst());
    }

    public boolean isSetHyperlinkClick() {
        return props.isSetHlinkClick();
    }

    @Internal
    public CTHyperlink getHyperlinkClick() {
        return props.isSetHlinkClick() ? props.getHlinkClick() : null;
    }

    @Internal
    public CTHyperlink getOrCreateHyperlinkClick() {
        return props.isSetHlinkClick() ? props.getHlinkClick() : props.addNewHlinkClick();
    }

    @Internal
    public void setHyperlinkClick(CTHyperlink hyperlink) {
        if (hyperlink == null) {
            if (props.isSetHlinkClick()) {
                props.unsetHlinkClick();
            }
        } else {
            props.setHlinkClick(hyperlink);
        }
    }

    public boolean isSetHyperlinkHover() {
        return props.isSetHlinkHover();
    }

    @Internal
    public CTHyperlink getHyperlinkHover() {
        return props.isSetHlinkHover() ? props.getHlinkHover() : null;
    }

    @Internal
    public CTHyperlink getOrCreateHyperlinkHover() {
        return props.isSetHlinkHover() ? props.getHlinkHover() : props.addNewHlinkHover();
    }

    @Internal
    public void setHyperlinkHover(CTHyperlink hyperlink) {
        if (hyperlink == null) {
            if (props.isSetHlinkHover()) {
                props.unsetHlinkHover();
            }
        } else {
            props.setHlinkHover(hyperlink);
        }
    }
}
