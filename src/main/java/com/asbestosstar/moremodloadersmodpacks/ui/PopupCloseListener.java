package com.asbestosstar.moremodloadersmodpacks.ui;

import javax.swing.JComboBox;
import javax.swing.SwingUtilities;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

/** Runs a deferred update after the popup has finished closing and handling selection. */
public final class PopupCloseListener implements PopupMenuListener {
    private final Runnable afterClose;

    private PopupCloseListener(Runnable afterClose) {
        this.afterClose = afterClose;
    }

    public static void install(JComboBox<?> combo, Runnable afterClose) {
        combo.addPopupMenuListener(new PopupCloseListener(afterClose));
    }

    @Override public void popupMenuWillBecomeVisible(PopupMenuEvent event) {}

    @Override public void popupMenuWillBecomeInvisible(PopupMenuEvent event) {
        SwingUtilities.invokeLater(afterClose);
    }

    @Override public void popupMenuCanceled(PopupMenuEvent event) {
        SwingUtilities.invokeLater(afterClose);
    }
}
