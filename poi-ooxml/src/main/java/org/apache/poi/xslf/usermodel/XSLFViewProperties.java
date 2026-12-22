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
import java.io.OutputStream;
import javax.xml.namespace.QName;

import org.apache.logging.log4j.Logger;
import org.apache.poi.logging.PoiLogManager;
import org.apache.poi.ooxml.POIXMLDocumentPart;
import org.apache.poi.openxml4j.opc.PackagePart;
import org.apache.xmlbeans.XmlException;
import org.apache.xmlbeans.XmlOptions;
import org.openxmlformats.schemas.presentationml.x2006.main.STViewType;
import org.openxmlformats.schemas.presentationml.x2006.main.CTViewProperties;
import org.openxmlformats.schemas.presentationml.x2006.main.ViewPrDocument;

/**
 * The view properties part of a presentation ({@code ppt/viewProps.xml}): how the presentation
 * was last looked at in the application, such as the view that was open and its zoom.
 * <p>
 * A part that cannot be parsed is logged and left as it is: saving the presentation writes it
 * back unchanged.
 *
 * @see XMLSlideShow#getViewProperties()
 * @since 6.1.0
 */
public class XSLFViewProperties extends POIXMLDocumentPart {
    private static final Logger LOG = PoiLogManager.getLogger(XSLFViewProperties.class);

    private CTViewProperties bean;

    /**
     * Construct an empty part for a new presentation.
     */
    XSLFViewProperties() {
        bean = CTViewProperties.Factory.newInstance();
    }

    /**
     * Construct the part from a package part
     *
     * @param part the package part holding the data
     */
    XSLFViewProperties(PackagePart part) throws IOException {
        super(part);
        try (InputStream is = part.getInputStream()) {
            bean = ViewPrDocument.Factory.parse(is, DEFAULT_XML_OPTIONS).getViewPr();
        } catch (XmlException e) {
            LOG.atWarn().withThrowable(e).log("Unable to read {}, it is ignored", part.getPartName());
        }
    }

    @Override
    protected void commit() throws IOException {
        if (bean == null) {
            // not parsed, so the part is left as it was read
            return;
        }
        XmlOptions xmlOptions = new XmlOptions(DEFAULT_XML_OPTIONS);
        xmlOptions.setSaveSyntheticDocumentElement(new QName(
                CTViewProperties.type.getName().getNamespaceURI(), "viewPr"));
        try (OutputStream out = getPackagePart().getOutputStream()) {
            bean.save(out, xmlOptions);
        }
    }

    /**
     * @return the underlying XML bean, or {@code null} if the part could not be parsed
     */
    public CTViewProperties getCTViewProperties() {
        return bean;
    }

    /**
     * @return the view the presentation was last saved in ({@code lastView}), the slide view
     *         if the part does not say
     */
    public STViewType.Enum getLastView() {
        return bean == null ? STViewType.SLD_VIEW : bean.getLastView();
    }

    /**
     * @param lastView the view the presentation opens in
     * @since 6.1.0
     */
    public void setLastView(STViewType.Enum lastView) {
        parsed().setLastView(lastView);
    }

    /**
     * @param showComments whether comments are shown
     * @since 6.1.0
     */
    public void setShowComments(boolean showComments) {
        parsed().setShowComments(showComments);
    }

    private CTViewProperties parsed() {
        if (bean == null) {
            throw new IllegalStateException("the view properties part could not be parsed");
        }
        return bean;
    }

    /**
     * @return whether comments are shown ({@code showComments}), {@code true} if the part does
     *         not say
     */
    public boolean isShowComments() {
        return bean == null || bean.getShowComments();
    }
}
