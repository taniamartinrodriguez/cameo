package cineverse.view;

import cineverse.model.*;
import cineverse.controller.CatalogController;
import javax.swing.*;
import javax.swing.event.*;
import java.awt.*;

public final class MainView extends JFrame {
    private static final Color BG = Color.decode("#0D0D0D"), PANEL = Color.decode("#242424"),
        RED = Color.decode("#B91C2B"), GOLD = Color.decode("#D4AF37"), IVORY = Color.decode("#F5EFE6");
    private final CatalogModel model;
    private final CatalogController controller;
    private final JPanel results = new JPanel();
    private final JLabel count = new JLabel();
    private final JButton saved = button("Mi lista", PANEL);
    private final JLabel heading = label("Descubre tu próxima película", 30, IVORY);

    public MainView(CatalogModel model, CatalogController controller) {
        super("Cineverse");
        this.model = model; this.controller = controller;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1100, 740); setMinimumSize(new Dimension(790, 560)); setLocationRelativeTo(null);
        JPanel root = new JPanel(new BorderLayout(24, 20)); root.setBackground(BG);
        root.setBorder(BorderFactory.createEmptyBorder(24, 32, 24, 32)); setContentPane(root);
        JPanel nav = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 0)); nav.setOpaque(false);
        nav.add(label("CINEVERSE", 26, GOLD)); JButton explore = button("Descubrir", RED); nav.add(explore); nav.add(saved);
        explore.addActionListener(e -> { heading.setText("Descubre tu próxima película"); controller.showSaved(false); });
        saved.addActionListener(e -> { heading.setText("Mi lista"); controller.showSaved(true); });
        root.add(nav, BorderLayout.NORTH);
        JPanel body = new JPanel(new BorderLayout(0, 16)); body.setOpaque(false); root.add(body, BorderLayout.CENTER);
        JPanel hero = new JPanel(); hero.setLayout(new BoxLayout(hero, BoxLayout.Y_AXIS)); hero.setOpaque(false);
        hero.add(heading); hero.add(Box.createVerticalStrut(8));
        JLabel notice = label("PROTOTIPO · Catálogo ficticio de prueba — TMDB aún no conectado", 13, GOLD); hero.add(notice);
        hero.add(Box.createVerticalStrut(18));
        JPanel toolbar = new JPanel(new BorderLayout(12, 0)); toolbar.setOpaque(false);
        JTextField search = new JTextField(); search.setBackground(PANEL); search.setForeground(IVORY); search.setCaretColor(IVORY);
        search.setFont(new Font("SansSerif",Font.PLAIN,16)); search.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Color.GRAY),BorderFactory.createEmptyBorder(9,12,9,12)));
        search.setToolTipText("Buscar por título");
        JLabel searchLabel = label("Buscar por título", 14, IVORY); searchLabel.setLabelFor(search);
        toolbar.add(searchLabel,BorderLayout.WEST); toolbar.add(search, BorderLayout.CENTER);
        JComboBox<SortOption> sort = new JComboBox<>(SortOption.values()); sort.setBackground(PANEL); sort.setForeground(IVORY);
        sort.addActionListener(e -> controller.sort((SortOption)sort.getSelectedItem())); toolbar.add(sort, BorderLayout.EAST);
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { update(); }
            public void removeUpdate(DocumentEvent e) { update(); }
            public void changedUpdate(DocumentEvent e) { update(); }
            private void update() { controller.search(search.getText()); }
        });
        hero.add(toolbar); hero.add(Box.createVerticalStrut(12)); count.setForeground(IVORY); hero.add(count);
        body.add(hero, BorderLayout.NORTH);
        results.setLayout(new BoxLayout(results, BoxLayout.Y_AXIS)); results.setBackground(BG);
        JScrollPane scroll = new JScrollPane(results); scroll.setBorder(null); scroll.getViewport().setBackground(BG);
        scroll.getVerticalScrollBar().setUnitIncrement(18); body.add(scroll, BorderLayout.CENTER);
        model.addListener(e -> render()); render();
    }

    private void render() {
        results.removeAll();
        java.util.List<Movie> visible = model.visibleMovies();
        count.setText(visible.size()+" resultado(s)"); saved.setText("Mi lista ("+model.savedCount()+")");
        if (visible.isEmpty()) results.add(label("No hay películas que coincidan.", 18, IVORY));
        for (Movie movie : visible) {
            JPanel card = new JPanel(new BorderLayout(18, 0)); card.setBackground(PANEL);
            card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0,4,0,0,RED),BorderFactory.createEmptyBorder(16,18,16,18)));
            card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 135));
            JPanel info = new JPanel(); info.setOpaque(false); info.setLayout(new BoxLayout(info,BoxLayout.Y_AXIS));
            info.add(label(movie.title(),22,IVORY)); info.add(Box.createVerticalStrut(5));
            info.add(label(movie.year()+"  ·  "+movie.genre()+"  ·  "+String.format(java.util.Locale.US,"%.1f / 10",movie.rating()),14,GOLD));
            JTextArea synopsis = new JTextArea(movie.synopsis()); synopsis.setEditable(false); synopsis.setLineWrap(true); synopsis.setWrapStyleWord(true); synopsis.setOpaque(false); synopsis.setForeground(IVORY);
            synopsis.setFont(new Font("SansSerif",Font.PLAIN,14)); info.add(Box.createVerticalStrut(7)); info.add(synopsis);
            card.add(info,BorderLayout.CENTER);
            JButton toggle = button(model.isSaved(movie.id()) ? "Retirar" : "+ Mi lista",model.isSaved(movie.id())?PANEL:RED);
            toggle.addActionListener(e -> controller.toggleSaved(movie.id()));
            JPanel action = new JPanel(new GridBagLayout()); action.setOpaque(false); action.add(toggle); card.add(action,BorderLayout.EAST);
            results.add(card); results.add(Box.createVerticalStrut(12));
        }
        results.revalidate(); results.repaint();
    }
    private static JLabel label(String text, int size, Color color) {
        JLabel l = new JLabel(text); l.setFont(new Font("SansSerif",Font.BOLD,size)); l.setForeground(color); return l;
    }
    private static JButton button(String name, Color background) {
        JButton b = new JButton(name); b.setBackground(background); b.setForeground(IVORY); b.setFocusPainted(false);
        b.setBorder(BorderFactory.createEmptyBorder(10,16,10,16)); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return b;
    }
}
