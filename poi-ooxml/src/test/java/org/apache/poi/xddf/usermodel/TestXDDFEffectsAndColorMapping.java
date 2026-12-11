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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Consumer;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;
import org.openxmlformats.schemas.drawingml.x2006.main.CTBlendEffect;
import org.openxmlformats.schemas.drawingml.x2006.main.CTColorMapping;
import org.openxmlformats.schemas.drawingml.x2006.main.CTEffectContainer;
import org.openxmlformats.schemas.drawingml.x2006.main.CTEffectList;
import org.openxmlformats.schemas.drawingml.x2006.main.CTFillOverlayEffect;
import org.openxmlformats.schemas.drawingml.x2006.main.CTFontReference;
import org.openxmlformats.schemas.drawingml.x2006.main.CTOuterShadowEffect;
import org.openxmlformats.schemas.drawingml.x2006.main.CTPresetShadowEffect;
import org.openxmlformats.schemas.drawingml.x2006.main.CTTableStyleTextStyle;

class TestXDDFEffectsAndColorMapping {
    @Test
    void testFontReference() {
        XDDFFontReference reference = new XDDFFontReference(CTFontReference.Factory.newInstance());
        assertNull(reference.getIndex());
        assertNull(reference.getColor());

        reference.setIndex(FontCollectionIndex.MAJOR);
        reference.setColor(XDDFColor.from(PresetColor.RED));

        assertEquals(FontCollectionIndex.MAJOR, reference.getIndex());
        assertPresetColor(PresetColor.RED, reference.getColor());

        // resetting with the currently attached object must not throw
        reference.setColor(reference.getColor());
        assertPresetColor(PresetColor.RED, reference.getColor());

        reference.setColor(null);
        assertNull(reference.getColor());
    }

    @Test
    void testOuterShadowScale() {
        XDDFOuterShadowEffect shadow = new XDDFOuterShadowEffect(CTOuterShadowEffect.Factory.newInstance());
        assertNull(shadow.getScaleHorizontal());
        assertNull(shadow.getScaleVertical());

        // the percentage union accepts both the fixed form and a percent string
        shadow.getXmlObject().setSx("50%");
        assertEquals(0.5, shadow.getScaleHorizontal(), 0);
        shadow.getXmlObject().setSy(50_000);
        assertEquals(0.5, shadow.getScaleVertical(), 0);

        shadow.setScaleHorizontal(0.75);
        assertEquals(0.75, shadow.getScaleHorizontal(), 0);
        assertEquals("75000", shadow.getXmlObject().getSx().toString());

        shadow.setScaleVertical(1.25);
        assertEquals(1.25, shadow.getScaleVertical(), 0);

        shadow.setScaleHorizontal(null);
        assertNull(shadow.getScaleHorizontal());
    }

    @Test
    void testColorMapping() {
        XDDFColorMapping mapping = new XDDFColorMapping(CTColorMapping.Factory.newInstance());

        assertMapping(ColorSchemeIndex.DARK_1, mapping::setBackground1, mapping::getBackground1);
        assertMapping(ColorSchemeIndex.LIGHT_1, mapping::setText1, mapping::getText1);
        assertMapping(ColorSchemeIndex.DARK_2, mapping::setBackground2, mapping::getBackground2);
        assertMapping(ColorSchemeIndex.LIGHT_2, mapping::setText2, mapping::getText2);
        assertMapping(ColorSchemeIndex.ACCENT_1, mapping::setAccent1, mapping::getAccent1);
        assertMapping(ColorSchemeIndex.ACCENT_2, mapping::setAccent2, mapping::getAccent2);
        assertMapping(ColorSchemeIndex.ACCENT_3, mapping::setAccent3, mapping::getAccent3);
        assertMapping(ColorSchemeIndex.ACCENT_4, mapping::setAccent4, mapping::getAccent4);
        assertMapping(ColorSchemeIndex.ACCENT_5, mapping::setAccent5, mapping::getAccent5);
        assertMapping(ColorSchemeIndex.ACCENT_6, mapping::setAccent6, mapping::getAccent6);
        assertMapping(ColorSchemeIndex.LINK, mapping::setHyperlink, mapping::getHyperlink);
        assertMapping(ColorSchemeIndex.FOLLOWED_LINK, mapping::setFollowedHyperlink, mapping::getFollowedHyperlink);
    }

    @Test
    void testTableStyleTextStyle() {
        XDDFTableStyleTextStyle style = new XDDFTableStyleTextStyle(CTTableStyleTextStyle.Factory.newInstance());
        assertNull(style.getBold());
        assertNull(style.getItalic());
        assertNull(style.getFontReference());
        assertNull(style.getColor());

        style.setBold(OnOffStyleType.ON);
        style.setItalic(OnOffStyleType.DEFAULT);
        style.getOrCreateFontReference().setIndex(FontCollectionIndex.MINOR);
        style.setColor(XDDFColor.from(PresetColor.RED));

        assertEquals(OnOffStyleType.ON, style.getBold());
        assertEquals(OnOffStyleType.DEFAULT, style.getItalic());
        assertNotNull(style.getFontReference());
        assertEquals(FontCollectionIndex.MINOR, style.getFontReference().getIndex());
        assertPresetColor(PresetColor.RED, style.getColor());

        style.setBold(null);
        style.setItalic(null);
        style.setFontReference(null);
        style.setColor(null);

        assertNull(style.getBold());
        assertNull(style.getItalic());
        assertNull(style.getFontReference());
        assertNull(style.getColor());
    }

    @Test
    void testBlendEffect() {
        XDDFBlendEffect effect = new XDDFBlendEffect(CTBlendEffect.Factory.newInstance());
        effect.setBlendMode(BlendMode.MULTIPLY);
        assertEquals(BlendMode.MULTIPLY, effect.getBlendMode());
        assertNull(effect.getContainer());

        XDDFEffectContainer container = effect.getOrCreateContainer();
        assertNotNull(container);
        assertSame(container.getXmlObject(), effect.getContainer().getXmlObject());
    }

    @Test
    void testFillOverlayEffect() {
        XDDFFillOverlayEffect effect = new XDDFFillOverlayEffect(CTFillOverlayEffect.Factory.newInstance());
        effect.setBlendMode(BlendMode.SCREEN);
        assertEquals(BlendMode.SCREEN, effect.getBlendMode());
        assertNull(effect.getFillProperties());

        effect.setFillProperties(new XDDFSolidFillProperties(XDDFColor.from(PresetColor.RED)));
        assertTrue(effect.getFillProperties() instanceof XDDFSolidFillProperties);

        effect.setFillProperties(null);
        assertNull(effect.getFillProperties());
    }

    @Test
    void testPresetShadowEffect() {
        XDDFPresetShadowEffect effect = new XDDFPresetShadowEffect(CTPresetShadowEffect.Factory.newInstance());
        effect.setPreset(PresetShadow.SHADOW_20);
        effect.setDistance(10.0);
        effect.setDirection(45.0);
        effect.setColor(XDDFColor.from(PresetColor.RED));

        assertEquals(PresetShadow.SHADOW_20, effect.getPreset());
        assertEquals(10.0, effect.getDistance(), 0.001);
        assertEquals(45.0, effect.getDirection(), 0.001);
        assertPresetColor(PresetColor.RED, effect.getColor());

        effect.setDistance(null);
        effect.setDirection(null);
        effect.setColor(null);

        assertNull(effect.getDistance());
        assertNull(effect.getDirection());
        assertNull(effect.getColor());
        assertThrows(IllegalArgumentException.class, () -> effect.setDistance(-1.0));
        assertThrows(IllegalArgumentException.class, () -> effect.setDirection(360.0));
    }

    @Test
    void testEffectListWiring() {
        XDDFEffectList list = new XDDFEffectList(CTEffectList.Factory.newInstance());
        assertNull(list.getFillOverlay());
        assertNull(list.getPresetShadow());

        XDDFFillOverlayEffect overlay = list.getOrCreateFillOverlay();
        overlay.setBlendMode(BlendMode.DARKEN);
        assertSame(overlay.getXmlObject(), list.getFillOverlay().getXmlObject());

        XDDFPresetShadowEffect shadow = list.getOrCreatePresetShadow();
        shadow.setPreset(PresetShadow.SHADOW_1);
        assertSame(shadow.getXmlObject(), list.getPresetShadow().getXmlObject());

        list.removeFillOverlay();
        list.removePresetShadow();
        assertNull(list.getFillOverlay());
        assertNull(list.getPresetShadow());
    }

    @Test
    void testEffectContainerBlendWiring() {
        XDDFEffectContainer container = new XDDFEffectContainer(CTEffectContainer.Factory.newInstance());
        assertTrue(container.getBlendEffects().isEmpty());

        XDDFBlendEffect effect = container.addNewBlend();
        effect.setBlendMode(BlendMode.LIGHTEN);
        assertEquals(1, container.getBlendEffects().size());
        assertSame(effect.getXmlObject(), container.getBlendEffects().get(0).getXmlObject());

        container.removeBlend(0);
        assertTrue(container.getBlendEffects().isEmpty());
    }

    private static void assertMapping(ColorSchemeIndex expected,
            Consumer<ColorSchemeIndex> setter, Supplier<ColorSchemeIndex> getter) {
        setter.accept(expected);
        assertEquals(expected, getter.get());
    }

    private static void assertPresetColor(PresetColor expected, XDDFColor actual) {
        assertTrue(actual instanceof XDDFColorPreset);
        assertEquals(expected, ((XDDFColorPreset) actual).getValue());
    }
}
