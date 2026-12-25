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
package org.apache.poi.xslf.usermodel;

import static org.apache.poi.ooxml.POIXMLTypeLoader.DEFAULT_XML_OPTIONS;

import java.io.IOException;
import java.io.InputStream;

import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.poi.sl.usermodel.MasterSheet;
import org.apache.xmlbeans.XmlException;
import org.openxmlformats.schemas.presentationml.x2006.main.CTHandoutMaster;
import org.openxmlformats.schemas.presentationml.x2006.main.HandoutMasterDocument;

/**
 * The handout master of a presentation ({@code ppt/handoutMasters/handoutMaster1.xml}): the
 * shapes and formatting of the pages that are printed as handouts.
 *
 * @see XMLSlideShow#getHandoutMaster()
 * @since 6.1.0
 */
public class XSLFHandoutMaster extends XSLFSheet
    implements MasterSheet<XSLFShape,XSLFTextParagraph> {
    private final CTHandoutMaster _slide;

    /**
     * Construct the handout master from a package part
     *
     * @param part the package part holding the data
     */
    XSLFHandoutMaster(PackagePart part) throws IOException, XmlException {
        super(part);
        try (InputStream stream = getPackagePart().getInputStream()) {
            _slide = HandoutMasterDocument.Factory.parse(stream, DEFAULT_XML_OPTIONS).getHandoutMaster();
            checkNodeDepth(_slide);
        }
    }

    @Override
    public CTHandoutMaster getXmlObject() {
        return _slide;
    }

    @Override
    protected String getRootElementName() {
        return "handoutMaster";
    }

    @Override
    public MasterSheet<XSLFShape,XSLFTextParagraph> getMasterSheet() {
        return null;
    }

    @Override
    boolean isSupportTheme() {
        return true;
    }

    @Override
    String mapSchemeColor(String schemeColor) {
        String handoutMasterColor = mapSchemeColor(_slide.getClrMap(), schemeColor);
        return handoutMasterColor == null ? schemeColor : handoutMasterColor;
    }
}
