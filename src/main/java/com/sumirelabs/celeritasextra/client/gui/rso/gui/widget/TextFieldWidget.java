/*
 * The MIT License (MIT)
 *
 * Copyright (c) 2021 FlashyReese
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 *
 * Adapted from Reese's Sodium Options mc26.4-2.2.9 (df07be3), client/gui/widget/TextFieldWidget.java.
 * Celeritas text, clipboard and input types; 1.12.2 character rules and colour-logic selection; no IME or Controlify hooks.
 */

package com.sumirelabs.celeritasextra.client.gui.rso.gui.widget;

import javax.annotation.Nullable;

import org.embeddedt.embeddium.impl.gui.framework.DrawContext;
import org.embeddedt.embeddium.impl.gui.framework.InteractionContext;
import org.embeddedt.embeddium.impl.gui.framework.TextComponent;
import org.lwjgl.input.Keyboard;

import com.sumirelabs.celeritasextra.client.gui.input.KeyInput;
import com.sumirelabs.celeritasextra.client.gui.navigation.ComponentPath;
import com.sumirelabs.celeritasextra.client.gui.navigation.FocusNavigationEvent;
import com.sumirelabs.celeritasextra.client.gui.rso.config.RsoConfig;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.layout.LayoutBounds;
import com.sumirelabs.celeritasextra.client.gui.rso.gui.theme.GuiThemes;

import net.minecraft.client.renderer.GlStateManager;

/**
 * Modern GUI rendering draws text above fills regardless of call order, so the background is filled before the
 * placeholder here. The selection keeps upstream's highlight-after-text order with the OR_REVERSE colour logic
 * that both the modern highlight pipeline and the 1.12.2 text field use.
 */
public class TextFieldWidget extends BaseWidget {

    private static final long CURSOR_ANIMATION_DURATION = 750;

    private final @Nullable TextComponent placeholder;
    protected boolean selecting;
    protected String text = "";
    protected int maxLength = 100;
    protected boolean visible = true;
    protected boolean editable = true;
    private int firstCharacterIndex;
    private int selectionStart;
    private int selectionEnd;
    private int lastCursorPosition;
    private long nextCursorUpdate;
    private boolean currentCursorState;
    private float currentCursorAlpha;

    public TextFieldWidget(LayoutBounds dim, @Nullable TextComponent placeholder) {
        super(dim);
        this.placeholder = placeholder;
    }

    /** Called whenever the text content changes. */
    protected void onTextChanged(String text) {
    }

    /** Called when Enter is pressed; the input carries modifiers such as Shift. */
    protected boolean onSubmit(InteractionContext context, KeyInput input) {
        return false;
    }

    /** Called on any direct user interaction (key press or mouse click). */
    protected void onInteraction() {
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (!this.isVisible()) {
            return;
        }

        updateCursorAlpha();

        this.drawRect(context, this.getX(), this.getY(), this.getLimitX(), this.getLimitY(), this.isFocused() ? GuiThemes.DEFAULT_BUTTON.bgHighlight : GuiThemes.DEFAULT_BUTTON.bgDefault);

        if (!this.isFocused() && this.text.isBlank() && this.placeholder != null) {
            this.drawString(context, this.placeholder, this.getX() + 6, this.getY() + 6, GuiThemes.DEFAULT_BUTTON.themeDarker);
        }

        int selectionStartOffset = this.selectionStart - this.firstCharacterIndex;
        int selectionEndOffset = this.selectionEnd - this.firstCharacterIndex;
        String displayedText = this.font.substrByWidth(this.text.substring(this.firstCharacterIndex), this.getInnerWidth());
        boolean isCursorWithinDisplayedText = selectionStartOffset >= 0 && selectionStartOffset <= displayedText.length();
        int textStartX = this.getX() + 6;
        int textStartY = this.getY() + 6;
        int textEndX = textStartX;

        if (selectionEndOffset > displayedText.length()) {
            selectionEndOffset = displayedText.length();
        }

        if (!displayedText.isEmpty()) {
            String preCursorText = isCursorWithinDisplayedText ? displayedText.substring(0, selectionStartOffset) : displayedText;
            this.drawString(context, preCursorText, textEndX, textStartY, 0xFFFFFFFF);
            textEndX = textEndX + this.font.getStringWidth(preCursorText);
        }

        boolean isCursorAtEnd = this.selectionStart < this.text.length() || this.text.length() >= this.maxLength;
        int cursorX = textEndX;
        if (!isCursorWithinDisplayedText) {
            cursorX = selectionStartOffset > 0 ? textStartX + this.getWidth() - 12 : textStartX;
        } else if (isCursorAtEnd) {
            --cursorX;
            --textEndX;
        }

        if (!displayedText.isEmpty() && isCursorWithinDisplayedText && selectionStartOffset < displayedText.length()) {
            this.drawString(context, displayedText.substring(selectionStartOffset), textEndX, textStartY, 0xFFFFFFFF);
        }

        // Cursor
        if (this.isFocused()) {
            int color = ((int) (this.currentCursorAlpha * 255) << 24) | 0x00D0D0D0;
            this.drawRect(context, cursorX, textStartY - 1, cursorX + 1, textStartY + 1 + this.font.lineHeight(), color);
        }

        // Highlighted text
        if (selectionEndOffset != selectionStartOffset) {
            int selectionEndX = textStartX + this.font.getStringWidth(displayedText.substring(0, selectionEndOffset));
            this.drawSelectionHighlight(context, cursorX, textStartY - 1, selectionEndX - 1, textStartY + 1 + this.font.lineHeight());
        }
    }

    @Override
    public boolean mouseClicked(InteractionContext context, double mouseX, double mouseY, int button) {
        int clickX = (int) Math.floor(mouseX) - this.getX() - 6;
        String displayedText = this.font.substrByWidth(this.text.substring(this.firstCharacterIndex), this.getInnerWidth());
        this.setCursor(this.font.substrByWidth(displayedText, clickX).length() + this.firstCharacterIndex);

        this.setFocused(this.isMouseOver(mouseX, mouseY));
        this.onInteraction();
        return this.isFocused();
    }

    private void drawSelectionHighlight(DrawContext context, int startX, int startY, int endX, int endY) {
        int temp;
        if (startX < endX) {
            temp = startX;
            startX = endX;
            endX = temp;
        }
        if (startY < endY) {
            temp = startY;
            startY = endY;
            endY = temp;
        }

        if (endX > this.getX() + this.getWidth()) {
            endX = this.getX() + this.getWidth();
        }
        if (startX > this.getX() + this.getWidth()) {
            startX = this.getX() + this.getWidth();
        }

        GlStateManager.enableColorLogic();
        GlStateManager.colorLogicOp(GlStateManager.LogicOp.OR_REVERSE);
        context.fill(startX, startY, endX, endY, GuiThemes.SELECTED_UNDERLINE);
        GlStateManager.disableColorLogic();
    }

    public String getSelectedText() {
        int selectionStartIndex = Math.min(this.selectionStart, this.selectionEnd);
        int selectionEndIndex = Math.max(this.selectionStart, this.selectionEnd);
        return this.text.substring(selectionStartIndex, selectionEndIndex);
    }

    public String getText() {
        return this.text;
    }

    public void write(String text) {
        int selectionStartIndex = Math.min(this.selectionStart, this.selectionEnd);
        int selectionEndIndex = Math.max(this.selectionStart, this.selectionEnd);
        int availableSpace = this.maxLength - this.text.length() - (selectionStartIndex - selectionEndIndex);
        String filteredText = filterText(text);
        int filteredTextLength = filteredText.length();

        if (availableSpace < filteredTextLength) {
            filteredText = filteredText.substring(0, availableSpace);
            filteredTextLength = availableSpace;
        }

        this.currentCursorState = true;
        this.nextCursorUpdate = System.currentTimeMillis() + CURSOR_ANIMATION_DURATION;
        this.text = new StringBuilder(this.text).replace(selectionStartIndex, selectionEndIndex, filteredText).toString();
        this.setSelectionStart(selectionStartIndex + filteredTextLength);
        this.setSelectionEnd(this.selectionStart);
        this.onTextChanged(this.text);
    }

    public boolean hasText() {
        return !this.text.isEmpty();
    }

    public void clearText() {
        if (this.text.isEmpty()) {
            return;
        }
        this.text = "";
        this.firstCharacterIndex = 0;
        this.selectionStart = 0;
        this.selectionEnd = 0;
        this.lastCursorPosition = 0;
        this.onTextChanged(this.text);
    }

    public void selectAllText() {
        this.setCursorToEnd();
        this.setSelectionEnd(0);
    }

    private void erase(int offset, boolean byWord) {
        if (byWord) {
            this.eraseWords(offset);
        } else {
            this.eraseCharacters(offset);
        }
    }

    public void eraseWords(int wordOffset) {
        if (!this.text.isEmpty()) {
            if (this.selectionEnd != this.selectionStart) {
                this.write("");
            } else {
                this.eraseCharacters(this.getWordSkipPosition(wordOffset) - this.selectionStart);
            }
        }
    }

    public void eraseCharacters(int characterOffset) {
        if (!this.text.isEmpty()) {
            if (this.selectionEnd != this.selectionStart) {
                this.write("");
            } else {
                int cursorPosWithOffset = this.getCursorPosWithOffset(characterOffset);
                int startIndex = Math.min(cursorPosWithOffset, this.selectionStart);
                int endIndex = Math.max(cursorPosWithOffset, this.selectionStart);
                if (startIndex != endIndex) {
                    this.text = new StringBuilder(this.text).delete(startIndex, endIndex).toString();
                    this.setCursor(startIndex);
                    this.onTextChanged(this.text);
                }
            }
        }
    }

    public int getWordSkipPosition(int wordOffset) {
        return this.getWordSkipPosition(wordOffset, this.getCursor());
    }

    private int getWordSkipPosition(int wordOffset, int cursorPosition) {
        return this.getWordSkipPosition(wordOffset, cursorPosition, true);
    }

    private int getWordSkipPosition(int wordOffset, int cursorPosition, boolean skipOverSpaces) {
        int newPosition = cursorPosition;
        boolean isNegativeOffset = wordOffset < 0;
        int absoluteOffset = Math.abs(wordOffset);

        for (int i = 0; i < absoluteOffset; ++i) {
            if (!isNegativeOffset) {
                int textLength = this.text.length();
                newPosition = this.text.indexOf(' ', newPosition);
                if (newPosition == -1) {
                    newPosition = textLength;
                } else {
                    while (skipOverSpaces && newPosition < textLength && this.text.charAt(newPosition) == ' ') {
                        ++newPosition;
                    }
                }
            } else {
                while (skipOverSpaces && newPosition > 0 && this.text.charAt(newPosition - 1) == ' ') {
                    --newPosition;
                }
                while (newPosition > 0 && this.text.charAt(newPosition - 1) != ' ') {
                    --newPosition;
                }
            }
        }

        return newPosition;
    }

    public int getCursor() {
        return this.selectionStart;
    }

    public void setCursor(int cursor) {
        this.setSelectionStart(cursor);
        if (!this.selecting) {
            this.setSelectionEnd(this.selectionStart);
        }
    }

    public void moveCursor(int offset) {
        this.setCursor(this.getCursorPosWithOffset(offset));
    }

    private int getCursorPosWithOffset(int offset) {
        return offsetByCodepoints(this.text, this.selectionStart, offset);
    }

    public void setSelectionStart(int cursor) {
        this.selectionStart = Math.clamp(cursor, 0, this.text.length());
    }

    public void setCursorToStart() {
        this.setCursor(0);
    }

    public void setCursorToEnd() {
        this.setCursor(this.text.length());
    }

    public void setSelectionEnd(int index) {
        int textLength = this.text.length();
        this.selectionEnd = Math.clamp(index, 0, textLength);
        if (this.firstCharacterIndex > textLength) {
            this.firstCharacterIndex = textLength;
        }

        int innerWidth = this.getInnerWidth();
        String displayText = this.font.substrByWidth(this.text.substring(this.firstCharacterIndex), innerWidth);
        int endIndex = displayText.length() + this.firstCharacterIndex;
        if (this.selectionEnd == this.firstCharacterIndex) {
            this.firstCharacterIndex -= this.font.substrByWidth(this.text, innerWidth, true).length();
        }

        if (this.selectionEnd > endIndex) {
            this.firstCharacterIndex += this.selectionEnd - endIndex;
        } else if (this.selectionEnd <= this.firstCharacterIndex) {
            this.firstCharacterIndex -= this.firstCharacterIndex - this.selectionEnd;
        }

        this.firstCharacterIndex = Math.clamp(this.firstCharacterIndex, 0, textLength);
    }

    @Override
    public boolean isActive() {
        return this.isVisible();
    }

    private boolean canConsumeTextInput() {
        return this.isVisible() && this.isFocused() && this.isEditable();
    }

    @Override
    public boolean capturesInput() {
        return this.canConsumeTextInput();
    }

    @Override
    public boolean charTyped(InteractionContext context, char character) {
        if (!this.canConsumeTextInput()) {
            return false;
        }
        if (isAllowedCharacter(character)) {
            if (this.editable) {
                this.write(String.valueOf(character));
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(InteractionContext context, KeyInput input) {
        this.onInteraction();
        if (!this.canConsumeTextInput()) {
            return false;
        } else {
            this.selecting = input.hasShiftDown();
            if (input.isSelectAll()) {
                this.setCursorToEnd();
                this.setSelectionEnd(0);
                return true;
            } else if (input.isCopy()) {
                context.setClipboard(this.getSelectedText());
                return true;
            } else if (input.isPaste()) {
                if (this.editable) {
                    this.write(context.getClipboard());
                }
                return true;
            } else if (input.isCut()) {
                context.setClipboard(this.getSelectedText());
                if (this.editable) {
                    this.write("");
                }
                return true;
            } else {
                switch (input.key()) {
                    case Keyboard.KEY_RETURN, Keyboard.KEY_NUMPADENTER -> {
                        return this.onSubmit(context, input);
                    }
                    case Keyboard.KEY_BACK -> {
                        if (this.editable) {
                            this.selecting = false;
                            this.erase(-1, input.hasControlDown());
                            this.selecting = input.hasShiftDown();
                        }
                        return true;
                    }
                    case Keyboard.KEY_DELETE -> {
                        if (this.editable) {
                            this.selecting = false;
                            this.erase(1, input.hasControlDown());
                            this.selecting = input.hasShiftDown();
                        }
                        return true;
                    }
                    case Keyboard.KEY_RIGHT -> {
                        if (input.hasControlDown()) {
                            this.setCursor(this.getWordSkipPosition(1));
                        } else {
                            this.moveCursor(1);
                        }
                        boolean state = this.getCursor() != this.lastCursorPosition && this.getCursor() != this.text.length() + 1;
                        this.lastCursorPosition = this.getCursor();
                        return state;
                    }
                    case Keyboard.KEY_LEFT -> {
                        if (input.hasControlDown()) {
                            this.setCursor(this.getWordSkipPosition(-1));
                        } else {
                            this.moveCursor(-1);
                        }
                        boolean state = this.getCursor() != this.lastCursorPosition && this.getCursor() != 0;
                        this.lastCursorPosition = this.getCursor();
                        return state;
                    }
                    case Keyboard.KEY_HOME -> {
                        this.setCursorToStart();
                        return true;
                    }
                    case Keyboard.KEY_END -> {
                        this.setCursorToEnd();
                        return true;
                    }
                    default -> {
                        return false;
                    }
                }
            }
        }
    }

    private void updateCursorAlpha() {
        if (RsoConfig.config().isReducedMotion()) {
            this.currentCursorAlpha = 1f;
            return;
        }

        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis >= this.nextCursorUpdate) {
            this.currentCursorState = !this.currentCursorState;
            this.nextCursorUpdate = currentTimeMillis + CURSOR_ANIMATION_DURATION;
        }

        float cursorAlpha = (float) (this.nextCursorUpdate - currentTimeMillis) / CURSOR_ANIMATION_DURATION;
        if (cursorAlpha <= 0.25f) {
            cursorAlpha *= 4f;
        } else if (cursorAlpha >= 0.75f) {
            cursorAlpha = (1 - cursorAlpha) * 4f;
        } else {
            cursorAlpha = 1f;
        }

        cursorAlpha = Math.clamp(cursorAlpha, 0f, 1f);
        this.currentCursorAlpha = this.currentCursorState ? 1 : 1 - cursorAlpha;
    }

    public boolean isVisible() {
        return this.visible;
    }

    public boolean isEditable() {
        return this.editable;
    }

    public int getInnerWidth() {
        return this.getWidth() - 12;
    }

    @Override
    public @Nullable ComponentPath nextFocusPath(FocusNavigationEvent event) {
        if (!this.visible) {
            return null;
        }
        return super.nextFocusPath(event);
    }

    /** Minecraft 1.12.2's {@code ChatAllowedCharacters} rule: no section sign, control characters or DEL. */
    private static boolean isAllowedCharacter(char character) {
        return character != '\u00A7' && character >= ' ' && character != 127;
    }

    private static String filterText(String text) {
        StringBuilder builder = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char character = text.charAt(i);
            if (isAllowedCharacter(character)) {
                builder.append(character);
            }
        }
        return builder.toString();
    }

    /** Moves {@code offset} code points from {@code index}, keeping surrogate pairs together and staying in bounds. */
    private static int offsetByCodepoints(String text, int index, int offset) {
        int length = text.length();
        if (offset >= 0) {
            for (int i = 0; index < length && i < offset; i++) {
                if (Character.isHighSurrogate(text.charAt(index++)) && index < length && Character.isLowSurrogate(text.charAt(index))) {
                    index++;
                }
            }
        } else {
            for (int i = offset; index > 0 && i < 0; i++) {
                index--;
                if (Character.isLowSurrogate(text.charAt(index)) && index > 0 && Character.isHighSurrogate(text.charAt(index - 1))) {
                    index--;
                }
            }
        }
        return index;
    }

}
