package com.asbestosstar.moremodloadersmodpacks.ui;

import java.awt.AWTEvent;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.ComboPopup;
import org.tlauncher.tlauncher.ui.ui.VersionComboBoxUI;

/** Hosts the Versions list inside the launcher window, without invoking Swing's PopupFactory. */
public final class InWindowVersionsPopup extends VersionComboBoxUI {
    @Override
    protected ComboPopup createPopup() {
        return new LayeredPopup(comboBox);
    }

    static final class LayeredPopup extends BasicComboPopup {
        private JPanel overlay;
        private final AWTEventListener dismissListener = this::dismissOnOutsideEvent;

        LayeredPopup(JComboBox<Object> combo) {
            super(combo);
        }

        @Override
        public void show() {
            JRootPane root = SwingUtilities.getRootPane(comboBox);
            if (overlay != null || root == null || !comboBox.isShowing()) {
                return;
            }
            JLayeredPane layer = root.getLayeredPane();
            Point origin = SwingUtilities.convertPoint(comboBox, 0, 0, layer);
            int width = Math.min(comboBox.getWidth(), layer.getWidth());
            int below = layer.getHeight() - origin.y - comboBox.getHeight();
            int above = origin.y;
            // A large catalog must not make BasicListUI measure every renderer on open.
            // Versions use single-line rows; measure a bounded sample and the selected row.
            int rows = Math.min(comboBox.getMaximumRowCount(), list.getModel().getSize());
            int cellHeight = list.getFontMetrics(list.getFont()).getHeight();
            for (int i = 0; i < rows; i++) {
                cellHeight = Math.max(cellHeight, renderedHeight(i));
            }
            int selectedIndex = comboBox.getSelectedIndex();
            if (selectedIndex >= rows && selectedIndex < list.getModel().getSize()) {
                cellHeight = Math.max(cellHeight, renderedHeight(selectedIndex));
            }
            int wanted = Math.max(1, rows) * cellHeight + 2;
            boolean openAbove = wanted > below && above > below;
            int height = Math.min(wanted, openAbove ? above : below);
            if (width <= 2 || height <= 2) {
                return;
            }
            int x = Math.max(0, Math.min(origin.x, layer.getWidth() - width));
            int y = openAbove ? origin.y - height : origin.y + comboBox.getHeight();

            comboBox.firePopupMenuWillBecomeVisible();
            int selected = comboBox.getSelectedIndex();
            list.setFixedCellWidth(Math.max(1, width - 2 - scroller.getVerticalScrollBar().getPreferredSize().width));
            list.setFixedCellHeight(cellHeight);
            list.setSelectedIndex(selected);
            overlay = new JPanel(new BorderLayout());
            overlay.setBorder(BorderFactory.createLineBorder(UIManager.getColor("controlShadow")));
            overlay.add(scroller, BorderLayout.CENTER);
            overlay.setBounds(x, y, width, height);
            scroller.setPreferredSize(new Dimension(width - 2, height - 2));
            layer.add(overlay, JLayeredPane.POPUP_LAYER, 0);
            overlay.validate();
            if (selected >= 0) {
                list.ensureIndexIsVisible(selected);
            }
            overlay.repaint();
            Toolkit.getDefaultToolkit().addAWTEventListener(dismissListener,
                    AWTEvent.MOUSE_EVENT_MASK | AWTEvent.WINDOW_EVENT_MASK);
        }

        private int renderedHeight(int index) {
            return list.getCellRenderer().getListCellRendererComponent(list,
                    list.getModel().getElementAt(index), index, false, false).getPreferredSize().height;
        }

        @Override
        public boolean isVisible() {
            return overlay != null;
        }

        @Override
        public void hide() {
            if (overlay == null) {
                return;
            }
            JPanel closing = overlay;
            overlay = null;
            Toolkit.getDefaultToolkit().removeAWTEventListener(dismissListener);
            if (closing.getParent() instanceof JLayeredPane layer) {
                layer.remove(closing);
                layer.repaint(closing.getBounds());
            }
            closing.remove(scroller);
            comboBox.firePopupMenuWillBecomeInvisible();
        }

        @Override
        public void uninstallingUI() {
            hide();
            super.uninstallingUI();
        }

        private void dismissOnOutsideEvent(AWTEvent event) {
            if (overlay == null) {
                return;
            }
            boolean outside = event.getID() == MouseEvent.MOUSE_PRESSED
                    && event.getSource() instanceof Component source
                    && !SwingUtilities.isDescendingFrom(source, comboBox)
                    && !SwingUtilities.isDescendingFrom(source, overlay);
            boolean deactivated = event.getID() == WindowEvent.WINDOW_DEACTIVATED
                    && event.getSource() == SwingUtilities.getWindowAncestor(comboBox);
            if (outside || deactivated) {
                comboBox.firePopupMenuCanceled();
                hide();
            }
        }
    }
}
