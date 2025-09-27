package budgetplanner;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.TitledBorder;
import javax.swing.event.ChangeEvent;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.plaf.basic.BasicSliderUI;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.Arc2D;
import java.io.FileWriter;
import java.io.IOException;
import java.text.NumberFormat;
import java.text.ParseException;
import java.util.Locale;
import java.util.prefs.Preferences;

public class BudgetPlanner extends JFrame {

    // --- Preferences keys ---
    private static final String PREF_INCOME = "income";
    private static final String PREF_FIXED = "fixed_expenses";
    private static final String PREF_SAV = "sav";
    private static final String PREF_EXP = "exp";
    private static final String PREF_FREE = "free";
    private static final String PREF_DARK = "dark";
    private static final String PREF_AUTOBAL = "autobal";

    // --- Colors ---
    private Color BG = new Color(245, 246, 248);
    private Color CARD = Color.WHITE;
    private Color TEXT = new Color(28, 32, 38);
    private Color SUBTEXT = new Color(90, 98, 110);
    private Color ACCENT = new Color(88, 101, 242);
    private Color OK = new Color(46, 204, 113);
    private Color WARN = new Color(241, 196, 15);
    private Color ERR = new Color(231, 76, 60);

    // Pie chart slice colors
    private Color SLICE_FIXED = new Color(231, 76, 60);
    private Color SLICE_SAV = new Color(52, 152, 219);
    private Color SLICE_EXP = new Color(155, 89, 182);
    private Color SLICE_FREE = new Color(46, 204, 113);

    // --- UI controls ---
    private JFormattedTextField incomeField, fixedExpenseField;
    private JSlider savingsSlider, expensesSlider, freeSlider;
    private JFormattedTextField savingsField, expensesField, freeField;
    private JLabel totalPctLabel, breakdownIncomeLabel;
    private JCheckBox autoBalanceCheck, darkModeCheck;
    private JButton resetBtn, exportBtn;
    private PieChartPanel pieChartPanel;

    // --- State ---
    private final NumberFormat currencyFmt = NumberFormat.getCurrencyInstance(new Locale("en", "ZA"));
    private final Preferences prefs = Preferences.userNodeForPackage(BudgetPlanner.class);

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            setSystemDpiAwareness();
            BudgetPlanner app = new BudgetPlanner();
            app.setVisible(true);
        });
    }

    public BudgetPlanner() {
        super("Smart Budget Planner");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(920, 600));
        setLocationRelativeTo(null);
        initUI();
        loadPrefs();
        applyTheme();
        recalcAndRender();
    }

    // DPI awareness
    private static void setSystemDpiAwareness() {
        System.setProperty("sun.java2d.uiScale.enabled", "true");
    }

    private void initUI() {
        // Top bar
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBorder(new EmptyBorder(12, 14, 10, 14));
        JLabel title = new JLabel("Smart Budget Planner");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 20f));

        JPanel topRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        autoBalanceCheck = new JCheckBox("Auto-balance to 100%");
        autoBalanceCheck.setSelected(true);
        autoBalanceCheck.addActionListener(e -> {
            savePrefs();
            recalcAndRender();
        });

        darkModeCheck = new JCheckBox("Dark mode");
        darkModeCheck.addActionListener(e -> {
            savePrefs();
            applyTheme();
            recalcAndRender();
        });

        topRight.add(autoBalanceCheck);
        topRight.add(darkModeCheck);

        topBar.add(title, BorderLayout.WEST);
        topBar.add(topRight, BorderLayout.EAST);

        // Left panel
        JPanel leftCard = cardPanel();
        leftCard.setLayout(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(6, 8, 6, 8);
        gc.gridx = 0; gc.gridy = 0; gc.weightx = 1; gc.fill = GridBagConstraints.HORIZONTAL;

        // Income
        JPanel incomePanel = sectionPanel("Monthly Income");
        incomeField = new JFormattedTextField(currencyFmt);
        incomeField.setValue(0.0);
        incomeField.setColumns(12);
        incomeField.addPropertyChangeListener("value", evt -> { savePrefs(); recalcAndRender(); });
        incomePanel.add(labeled(incomeField, "Enter your income (e.g., R 18,000)"));
        leftCard.add(incomePanel, gc);

        // Fixed expenses
        gc.gridy++;
        JPanel fixedPanel = sectionPanel("Fixed Expenses");
        fixedExpenseField = new JFormattedTextField(currencyFmt);
        fixedExpenseField.setValue(0.0);
        fixedExpenseField.setColumns(12);
        fixedExpenseField.addPropertyChangeListener("value", evt -> { savePrefs(); recalcAndRender(); });
        fixedPanel.add(labeled(fixedExpenseField, "Enter fixed expenses (e.g., Rent R 5,000)"));
        leftCard.add(fixedPanel, gc);

        // Sliders
        gc.gridy++;
        JPanel sliders = sectionPanel("Allocate Percentages");
        savingsSlider = createSlider();
        expensesSlider = createSlider();
        freeSlider = createSlider();

        savingsField = createPercentField(savingsSlider);
        expensesField = createPercentField(expensesSlider);
        freeField = createPercentField(freeSlider);

        totalPctLabel = new JLabel();

        sliders.setLayout(new GridBagLayout());
        GridBagConstraints g2 = new GridBagConstraints();
        g2.insets = new Insets(4, 6, 4, 6);
        g2.gridx = 0; g2.gridy = 0; g2.weightx = 1; g2.fill = GridBagConstraints.HORIZONTAL;
        sliders.add(row("Savings", savingsSlider, savingsField), g2);
        g2.gridy++; sliders.add(row("Expenses", expensesSlider, expensesField), g2);
        g2.gridy++; sliders.add(row("Free to Spend", freeSlider, freeField), g2);
        g2.gridy++;
        JPanel totalPanel = new JPanel(new BorderLayout());
        totalPanel.add(new JLabel("Total:"), BorderLayout.WEST);
        totalPanel.add(totalPctLabel, BorderLayout.EAST);
        sliders.add(totalPanel, g2);

        leftCard.add(sliders, gc);

        // Buttons
        gc.gridy++;
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        resetBtn = pillButton("Reset 50 / 30 / 20");
        resetBtn.addActionListener(e -> { setPercents(20, 50, 30); savePrefs(); recalcAndRender(); });
        exportBtn = pillButton("Export CSV");
        exportBtn.addActionListener(e -> exportCSV());
        actions.add(resetBtn); actions.add(exportBtn);
        leftCard.add(actions, gc);

        // Right panel
        JPanel rightCard = cardPanel();
        rightCard.setLayout(new BorderLayout(8, 8));
        pieChartPanel = new PieChartPanel();
        pieChartPanel.setPreferredSize(new Dimension(360, 360));

        JPanel breakdown = sectionPanel("Breakdown");
        breakdown.setLayout(new GridLayout(0, 1, 6, 6));
        breakdownIncomeLabel = new JLabel("—");
        breakdown.add(breakdownIncomeLabel);
        breakdown.add(new JLabel("Tip: Use Auto-balance to keep total at 100%."));

        JPanel rightTop = sectionPanel("Budget Overview");
        rightTop.setLayout(new BorderLayout(6, 6));
        rightTop.add(pieChartPanel, BorderLayout.CENTER);

        rightCard.add(rightTop, BorderLayout.CENTER);
        rightCard.add(breakdown, BorderLayout.SOUTH);

        // Layout root
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBorder(new EmptyBorder(10, 10, 10, 10));
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftCard, rightCard);
        split.setResizeWeight(0.52);
        split.setDividerSize(8);
        root.add(topBar, BorderLayout.NORTH);
        root.add(split, BorderLayout.CENTER);
        setContentPane(root);

        // Defaults
        setPercents(20, 50, 30);
        ChangeListenerEx listener = new ChangeListenerEx();
        savingsSlider.addChangeListener(listener);
        expensesSlider.addChangeListener(listener);
        freeSlider.addChangeListener(listener);
    }

    private JPanel cardPanel() {
        JPanel p = new JPanel();
        p.setBorder(new CompoundBorder(new TitledBorder(""), new EmptyBorder(12, 12, 12, 12)));
        return p;
    }

    private JPanel sectionPanel(String title) {
        JPanel p = new JPanel();
        TitledBorder tb = BorderFactory.createTitledBorder(title);
        tb.setTitleFont(tb.getTitleFont().deriveFont(Font.BOLD));
        p.setBorder(new CompoundBorder(tb, new EmptyBorder(10, 10, 10, 10)));
        return p;
    }

    private JButton pillButton(String text) {
        JButton b = new JButton(text);
        b.setFocusPainted(false);
        b.setBorder(BorderFactory.createEmptyBorder(10, 16, 10, 16));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private JPanel labeled(JComponent c, String helper) {
        JPanel p = new JPanel(new BorderLayout(4, 4));
        p.add(c, BorderLayout.CENTER);
        JLabel h = new JLabel(helper);
        h.setFont(h.getFont().deriveFont(12f));
        p.add(h, BorderLayout.SOUTH);
        return p;
    }

    private JPanel row(String label, JSlider slider, JFormattedTextField field) {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(2, 2, 2, 2);
        g.gridx = 0; g.gridy = 0; g.anchor = GridBagConstraints.WEST;
        p.add(new JLabel(label), g);
        g.gridx = 1; g.weightx = 1; g.fill = GridBagConstraints.HORIZONTAL;
        p.add(slider, g);
        g.gridx = 2; g.weightx = 0;
        p.add(field, g);
        return p;
    }

    private JSlider createSlider() {
        JSlider s = new JSlider(0, 100, 0);
        s.setMajorTickSpacing(10);
        s.setPaintTicks(true);
        s.setUI(new BasicSliderUI(s));
        return s;
    }

    private JFormattedTextField createPercentField(JSlider slider) {
        NumberFormat intFmt = NumberFormat.getIntegerInstance();
        JFormattedTextField field = new JFormattedTextField(intFmt);
        field.setColumns(3);
        field.setValue(slider.getValue());

        // Sync slider → field
        slider.addChangeListener(e -> field.setValue(slider.getValue()));

        // Sync field → slider
        field.addActionListener(e -> updateSliderFromField(slider, field));
        field.addFocusListener(new FocusAdapter() {
            @Override public void focusLost(FocusEvent e) {
                updateSliderFromField(slider, field);
            }
        });
        return field;
    }

    private void updateSliderFromField(JSlider slider, JFormattedTextField field) {
        try {
            field.commitEdit();
            int val = ((Number) field.getValue()).intValue();
            val = Math.max(0, Math.min(100, val));
            slider.setValue(val);
        } catch (ParseException ignored) {}
    }

    private void setPercents(int sav, int exp, int free) {
        savingsSlider.setValue(sav);
        expensesSlider.setValue(exp);
        freeSlider.setValue(free);
        updateLabels();
    }

    private void updateLabels() {
        int total = savingsSlider.getValue() + expensesSlider.getValue() + freeSlider.getValue();
        totalPctLabel.setText(total + " %");
        totalPctLabel.setForeground(total == 100 ? OK : (total > 100 ? ERR : WARN));
    }

    private void recalcAndRender() {
        updateLabels();
        pieChartPanel.repaint();
        updateBreakdownLabels();
    }

    private void updateBreakdownLabels() {
        double income = getIncome();
        double fixed = getFixedExpenses();
        double remaining = Math.max(0, income - fixed);

        int sav = savingsSlider.getValue();
        int exp = expensesSlider.getValue();
        int fre = freeSlider.getValue();

        double savAmt = remaining * sav / 100.0;
        double expAmt = remaining * exp / 100.0;
        double freAmt = remaining * fre / 100.0;

        String txt = "<html>"
                + "Income: <b>" + currencyFmt.format(income) + "</b><br>"
                + "Fixed Expenses: <b>" + currencyFmt.format(fixed) + "</b><br>"
                + "Remaining: <b>" + currencyFmt.format(remaining) + "</b><br><br>"
                + "Savings (" + sav + "%): <b>" + currencyFmt.format(savAmt) + "</b><br>"
                + "Expenses (" + exp + "%): <b>" + currencyFmt.format(expAmt) + "</b><br>"
                + "Free (" + fre + "%): <b>" + currencyFmt.format(freAmt) + "</b>"
                + "</html>";
        breakdownIncomeLabel.setText(txt);
    }

    private double getIncome() {
        Object v = incomeField.getValue();
        if (v instanceof Number) return ((Number) v).doubleValue();
        return 0.0;
    }

    private double getFixedExpenses() {
        Object v = fixedExpenseField.getValue();
        if (v instanceof Number) return ((Number) v).doubleValue();
        return 0.0;
    }

    private void exportCSV() {
        double income = getIncome();
        double fixed = getFixedExpenses();
        double remaining = Math.max(0, income - fixed);

        int sav = savingsSlider.getValue();
        int exp = expensesSlider.getValue();
        int fre = freeSlider.getValue();

        double savAmt = remaining * sav / 100.0;
        double expAmt = remaining * exp / 100.0;
        double freAmt = remaining * fre / 100.0;

        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Export Budget as CSV");
        fc.setSelectedFile(new java.io.File("budget_breakdown.csv"));
        fc.setFileFilter(new FileNameExtensionFilter("CSV Files", "csv"));

        if (fc.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            java.io.File f = fc.getSelectedFile();
            if (!f.getName().toLowerCase().endsWith(".csv")) {
                f = new java.io.File(f.getParentFile(), f.getName() + ".csv");
            }
            try (FileWriter w = new FileWriter(f)) {
                w.write("Category,Percent,Amount\n");
                w.write("Income,100," + income + "\n");
                w.write("Fixed Expenses,NA," + fixed + "\n");
                w.write("Savings," + sav + "," + savAmt + "\n");
                w.write("Expenses," + exp + "," + expAmt + "\n");
                w.write("Free," + fre + "," + freAmt + "\n");
                JOptionPane.showMessageDialog(this, "Exported:\n" + f.getAbsolutePath(),
                        "Export Complete", JOptionPane.INFORMATION_MESSAGE);
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Failed: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void savePrefs() {
        prefs.putDouble(PREF_INCOME, getIncome());
        prefs.putDouble(PREF_FIXED, getFixedExpenses());
        prefs.putInt(PREF_SAV, savingsSlider.getValue());
        prefs.putInt(PREF_EXP, expensesSlider.getValue());
        prefs.putInt(PREF_FREE, freeSlider.getValue());
        prefs.putBoolean(PREF_DARK, darkModeCheck.isSelected());
        prefs.putBoolean(PREF_AUTOBAL, autoBalanceCheck.isSelected());
    }

    private void loadPrefs() {
        incomeField.setValue(prefs.getDouble(PREF_INCOME, 0.0));
        fixedExpenseField.setValue(prefs.getDouble(PREF_FIXED, 0.0));
        setPercents(prefs.getInt(PREF_SAV, 20), prefs.getInt(PREF_EXP, 50), prefs.getInt(PREF_FREE, 30));
        darkModeCheck.setSelected(prefs.getBoolean(PREF_DARK, false));
        autoBalanceCheck.setSelected(prefs.getBoolean(PREF_AUTOBAL, true));
    }

    // --- Theme handling ---
    private void applyTheme() {
        boolean dark = darkModeCheck.isSelected();
        if (dark) {
            BG = new Color(24, 26, 31);
            CARD = new Color(32, 35, 42);
            TEXT = new Color(235, 241, 255);
            SUBTEXT = new Color(170, 178, 192);
            ACCENT = new Color(104, 109, 224);
            OK = new Color(56, 217, 130);
            WARN = new Color(246, 201, 14);
            ERR = new Color(235, 77, 75);

            SLICE_FIXED = new Color(192, 57, 43);
            SLICE_SAV = new Color(52, 152, 219);
            SLICE_EXP = new Color(155, 89, 182);
            SLICE_FREE = new Color(46, 204, 113);
        } else {
            BG = new Color(245, 246, 248);
            CARD = Color.WHITE;
            TEXT = new Color(28, 32, 38);
            SUBTEXT = new Color(90, 98, 110);
            ACCENT = new Color(88, 101, 242);
            OK = new Color(46, 204, 113);
            WARN = new Color(241, 196, 15);
            ERR = new Color(231, 76, 60);

            SLICE_FIXED = new Color(231, 76, 60);
            SLICE_SAV = new Color(52, 152, 219);
            SLICE_EXP = new Color(155, 89, 182);
            SLICE_FREE = new Color(46, 204, 113);
        }

        getContentPane().setBackground(BG);
        setPanelColors((JComponent) getContentPane());
        repaint();
    }

    private void setPanelColors(JComponent comp) {
        comp.setBackground(BG);
        for (Component c : comp.getComponents()) {
            if (c instanceof JPanel) {
                JPanel p = (JPanel) c;
                if (p.getBorder() instanceof CompoundBorder || p.getBorder() instanceof TitledBorder) {
                    p.setBackground(CARD);
                } else {
                    p.setBackground(BG);
                }
                setPanelColorsDeep(p);
            } else {
                applyToLeaf(c);
            }
        }
    }

    private void setPanelColorsDeep(JPanel p) {
        for (Component cc : p.getComponents()) {
            applyToLeaf(cc);
            if (cc instanceof JComponent) {
                setPanelColors((JComponent) cc);
            }
        }
    }

    private void applyToLeaf(Component c) {
        if (c instanceof JLabel) {
            ((JLabel) c).setForeground(TEXT);
        } else if (c instanceof JButton) {
            JButton b = (JButton) c;
            b.setBackground(ACCENT);
            b.setForeground(Color.WHITE);
            b.setBorderPainted(false);
        } else if (c instanceof JCheckBox) {
            ((JCheckBox) c).setForeground(TEXT);
            c.setBackground(CARD);
        } else if (c instanceof JSlider) {
            c.setBackground(CARD);
        } else if (c instanceof JFormattedTextField) {
            c.setBackground(Color.WHITE);
            ((JFormattedTextField) c).setForeground(TEXT);
        } else if (c instanceof JTextField) {
            c.setBackground(Color.WHITE);
            c.setForeground(TEXT);
        }
    }

    private class ChangeListenerEx implements javax.swing.event.ChangeListener {
        @Override public void stateChanged(ChangeEvent e) { recalcAndRender(); savePrefs(); }
    }

    // Pie chart
    private class PieChartPanel extends JPanel {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            setBackground(CARD);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth(), h = getHeight(), size = Math.min(w, h) - 30;
            int x = (w - size) / 2, y = (h - size) / 2;

            double income = getIncome(), fixed = getFixedExpenses();
            double remaining = Math.max(0, income - fixed);

            int sav = savingsSlider.getValue(), exp = expensesSlider.getValue(), fre = freeSlider.getValue();
            double total = Math.max(1, sav + exp + fre);

            double start = 90;

            // Fixed
            double fixedAng = 360.0 * fixed / Math.max(1, income);
            g2.setColor(SLICE_FIXED);
            g2.fill(new Arc2D.Double(x, y, size, size, start, -fixedAng, Arc2D.PIE));
            start -= fixedAng;

            // Savings
            double angSav = 360.0 * (sav / total) * (remaining / income);
            g2.setColor(SLICE_SAV);
            g2.fill(new Arc2D.Double(x, y, size, size, start, -angSav, Arc2D.PIE));
            start -= angSav;

            // Expenses
            double angExp = 360.0 * (exp / total) * (remaining / income);
            g2.setColor(SLICE_EXP);
            g2.fill(new Arc2D.Double(x, y, size, size, start, -angExp, Arc2D.PIE));
            start -= angExp;

            // Free
            double angFree = 360.0 * (fre / total) * (remaining / income);
            g2.setColor(SLICE_FREE);
            g2.fill(new Arc2D.Double(x, y, size, size, start, -angFree, Arc2D.PIE));

            // Inner circle for donut style
            int inner = (int) (size * 0.50);
            int ix = x + (size - inner) / 2;
            int iy = y + (size - inner) / 2;
            g2.setColor(CARD);
            g2.fillOval(ix, iy, inner, inner);

            // Labels
            g2.setColor(TEXT);
            g2.setFont(new Font("SansSerif", Font.BOLD, 14));
            String centerText = currencyFmt.format(income);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(centerText, ix + (inner - fm.stringWidth(centerText)) / 2, iy + inner / 2);

            g2.dispose();
        }
    }
}
