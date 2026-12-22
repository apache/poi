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
import org.openxmlformats.schemas.presentationml.x2006.main.CTIndexRange;
import org.openxmlformats.schemas.presentationml.x2006.main.CTShowProperties;
import org.openxmlformats.schemas.presentationml.x2006.main.CTPresentationProperties;
import org.openxmlformats.schemas.presentationml.x2006.main.PresentationPrDocument;

/**
 * The presentation properties part of a presentation ({@code ppt/presProps.xml}): settings of
 * the presentation that are not part of its content, such as how the slide show is run.
 * <p>
 * A part that cannot be parsed is logged and left as it is: saving the presentation writes it
 * back unchanged.
 *
 * @see XMLSlideShow#getPresentationProperties()
 * @since 6.1.0
 */
public class XSLFPresentationProperties extends POIXMLDocumentPart {
    private static final Logger LOG = PoiLogManager.getLogger(XSLFPresentationProperties.class);

    private CTPresentationProperties bean;

    /**
     * Construct an empty part for a new presentation.
     */
    XSLFPresentationProperties() {
        bean = CTPresentationProperties.Factory.newInstance();
    }

    /**
     * Construct the part from a package part
     *
     * @param part the package part holding the data
     */
    XSLFPresentationProperties(PackagePart part) throws IOException {
        super(part);
        try (InputStream is = part.getInputStream()) {
            bean = PresentationPrDocument.Factory.parse(is, DEFAULT_XML_OPTIONS).getPresentationPr();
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
                CTPresentationProperties.type.getName().getNamespaceURI(), "presentationPr"));
        try (OutputStream out = getPackagePart().getOutputStream()) {
            bean.save(out, xmlOptions);
        }
    }

    /**
     * How a slide show is shown
     */
    public enum ShowType {
        /** full screen, run by a speaker ({@code p:present}); what PowerPoint does if nothing is set */
        PRESENTER,
        /** in a window, browsed by one person ({@code p:browse}) */
        BROWSE,
        /** full screen, unattended ({@code p:kiosk}) */
        KIOSK
    }

    /**
     * @return the underlying XML bean, or {@code null} if the part could not be parsed
     */
    public CTPresentationProperties getCTPresentationProperties() {
        return bean;
    }

    /**
     * @return how the slide show is shown, {@link ShowType#PRESENTER} if the part does not say
     */
    public ShowType getShowType() {
        CTShowProperties showPr = getShowPr();
        if (showPr != null && showPr.isSetKiosk()) {
            return ShowType.KIOSK;
        }
        if (showPr != null && showPr.isSetBrowse()) {
            return ShowType.BROWSE;
        }
        return ShowType.PRESENTER;
    }

    /**
     * @return whether the slide show starts again after the last slide ({@code loop}),
     *         {@code false} if the part does not say
     */
    public boolean isLoop() {
        CTShowProperties showPr = getShowPr();
        return showPr != null && showPr.getLoop();
    }

    /**
     * @return whether the slide show plays the recorded narration ({@code showNarration}),
     *         {@code false} if the part does not say
     */
    public boolean isShowNarration() {
        CTShowProperties showPr = getShowPr();
        return showPr != null && showPr.getShowNarration();
    }

    /**
     * @return whether the slide show plays animations ({@code showAnimation}), {@code true} if
     *         the part does not say
     */
    public boolean isShowAnimation() {
        CTShowProperties showPr = getShowPr();
        return showPr == null || showPr.getShowAnimation();
    }

    /**
     * @return whether the slide show advances with the timings of the slides
     *         ({@code useTimings}), {@code true} if the part does not say
     */
    public boolean isUseTimings() {
        CTShowProperties showPr = getShowPr();
        return showPr == null || showPr.getUseTimings();
    }

    /**
     * @param showType how the slide show is shown
     * @since 6.1.0
     */
    public void setShowType(ShowType showType) {
        CTShowProperties showPr = getOrAddShowPr();
        if (showPr.isSetPresent()) {
            showPr.unsetPresent();
        }
        if (showPr.isSetBrowse()) {
            showPr.unsetBrowse();
        }
        if (showPr.isSetKiosk()) {
            showPr.unsetKiosk();
        }
        switch (showType) {
            case BROWSE -> showPr.addNewBrowse();
            case KIOSK -> showPr.addNewKiosk();
            default -> showPr.addNewPresent();
        }
    }

    /**
     * @param loop whether the slide show starts again after the last slide
     * @since 6.1.0
     */
    public void setLoop(boolean loop) {
        getOrAddShowPr().setLoop(loop);
    }

    /**
     * @param showNarration whether the slide show plays the recorded narration
     * @since 6.1.0
     */
    public void setShowNarration(boolean showNarration) {
        getOrAddShowPr().setShowNarration(showNarration);
    }

    /**
     * @param showAnimation whether the slide show plays animations
     * @since 6.1.0
     */
    public void setShowAnimation(boolean showAnimation) {
        getOrAddShowPr().setShowAnimation(showAnimation);
    }

    /**
     * @param useTimings whether the slide show advances with the timings of the slides
     * @since 6.1.0
     */
    public void setUseTimings(boolean useTimings) {
        getOrAddShowPr().setUseTimings(useTimings);
    }

    /**
     * @return the id of the custom show that is presented in place of all the slides of the
     *         presentation, or {@code null} if none is
     * @see XSLFCustomShow#getId()
     * @since 6.1.0
     */
    public Long getCustomShowId() {
        CTShowProperties showPr = getShowPr();
        return showPr != null && showPr.isSetCustShow() ? showPr.getCustShow().getId() : null;
    }

    /**
     * Sets the custom show that is presented in place of all the slides of the presentation.
     *
     * @param customShow a custom show of the presentation, or {@code null} to present all
     *        of its slides
     * @since 6.1.0
     */
    public void setCustomShow(XSLFCustomShow customShow) {
        if (customShow == null && getShowPr() == null) {
            return;
        }
        CTShowProperties showPr = getOrAddShowPr();
        if (showPr.isSetSldRg()) {
            showPr.unsetSldRg();
        }
        if (customShow == null) {
            if (showPr.isSetCustShow()) {
                showPr.unsetCustShow();
            }
            if (!showPr.isSetSldAll()) {
                showPr.addNewSldAll();
            }
        } else {
            if (showPr.isSetSldAll()) {
                showPr.unsetSldAll();
            }
            (showPr.isSetCustShow() ? showPr.getCustShow() : showPr.addNewCustShow()).setId(customShow.getId());
        }
    }

    /**
     * @return the number of the first of the slides that are presented in place of all the
     *         slides of the presentation ({@code p:sldRg/@st}), from 1, or {@code null} if no
     *         range of slides is set
     * @see #getSlideRangeEnd()
     * @since 6.1.0
     */
    public Integer getSlideRangeStart() {
        CTShowProperties showPr = getShowPr();
        return showPr != null && showPr.isSetSldRg() ? (int) showPr.getSldRg().getSt() : null;
    }

    /**
     * @return the number of the last of the slides that are presented in place of all the
     *         slides of the presentation ({@code p:sldRg/@end}), from 1, or {@code null} if no
     *         range of slides is set
     * @see #getSlideRangeStart()
     * @since 6.1.0
     */
    public Integer getSlideRangeEnd() {
        CTShowProperties showPr = getShowPr();
        return showPr != null && showPr.isSetSldRg() ? (int) showPr.getSldRg().getEnd() : null;
    }

    /**
     * Sets the range of slides that is presented in place of all the slides of the
     * presentation, or of a custom show. To present all the slides again, use
     * {@link #setCustomShow(XSLFCustomShow) setCustomShow(null)}.
     * <p>
     * The range is of slide numbers, so it is of other slides once slides before its end are
     * added or moved. {@link XMLSlideShow#removeSlide(int)} keeps the range on the slides it
     * was on.
     *
     * @param first the number of the first slide, from 1
     * @param last the number of the last slide, not less than {@code first}
     * @throws IllegalArgumentException if the numbers are not a range of slide numbers
     * @since 6.1.0
     */
    public void setSlideRange(int first, int last) {
        if (first < 1 || last < first) {
            throw new IllegalArgumentException("Not a range of slide numbers: " + first + " to " + last);
        }
        CTShowProperties showPr = getOrAddShowPr();
        if (showPr.isSetSldAll()) {
            showPr.unsetSldAll();
        }
        if (showPr.isSetCustShow()) {
            showPr.unsetCustShow();
        }
        CTIndexRange range = showPr.isSetSldRg() ? showPr.getSldRg() : showPr.addNewSldRg();
        range.setSt(first);
        range.setEnd(last);
    }

    /**
     * Keeps the range of slides that is presented on the slides it was on when a slide is
     * removed. A range that has no slide left is replaced by all the slides.
     *
     * @param number the number the removed slide had, from 1
     */
    void slideRemoved(int number) {
        CTShowProperties showPr = getShowPr();
        if (showPr == null || !showPr.isSetSldRg()) {
            return;
        }
        CTIndexRange range = showPr.getSldRg();
        long first = range.getSt();
        long last = range.getEnd();
        if (number > last) {
            return;
        }
        if (number < first) {
            first--;
        }
        last--;
        if (last < first || last < 1) {
            showPr.unsetSldRg();
            showPr.addNewSldAll();
        } else {
            range.setSt(Math.max(first, 1));
            range.setEnd(last);
        }
    }

    private CTShowProperties getOrAddShowPr() {
        if (bean == null) {
            throw new IllegalStateException("the presentation properties part could not be parsed");
        }
        return bean.isSetShowPr() ? bean.getShowPr() : bean.addNewShowPr();
    }

    private CTShowProperties getShowPr() {
        return bean != null && bean.isSetShowPr() ? bean.getShowPr() : null;
    }
}
