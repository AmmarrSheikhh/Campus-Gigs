
package com.campusgigs.pl;

import com.campusgigs.bl.AuthService;
import com.campusgigs.model.*;
import com.campusgigs.util.PasswordHasher;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.*;
import java.util.List;

public class MainDashboardFrame extends JFrame {

    private final AuthService auth = new AuthService();
    private User currentUser;

    private final Color navy = new Color(25, 45, 75);

    public MainDashboardFrame() {
        setTitle("Campus Gigs");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(900, 620);
        setLocationRelativeTo(null);
        showLogin();
    }

    private JPanel page(String title) {

        JPanel p = new JPanel(new BorderLayout(12, 12));
        p.setBorder(new EmptyBorder(22, 28, 22, 28));

        JLabel h = new JLabel(title);
        h.setFont(new Font("SansSerif", Font.BOLD, 25));
        h.setForeground(navy);

        p.add(h, BorderLayout.NORTH);

        return p;
    }

    private void showLogin() {

        JPanel p = page("Campus Gigs — Welcome");

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();

        c.insets = new Insets(8, 8, 8, 8);
        c.fill = GridBagConstraints.HORIZONTAL;

        JTextField email = new JTextField(24);
        JPasswordField pass = new JPasswordField(24);

        JButton login = new JButton("Login");
        JButton register = new JButton("Create account");

        int y = 0;

        addRow(form, c, y++, "Email", email);
        addRow(form, c, y++, "Password", pass);

        c.gridx = 1;
        c.gridy = y++;
        form.add(login, c);

        c.gridy = y;
        form.add(register, c);

        p.add(form, BorderLayout.CENTER);

        login.addActionListener(e -> {

            try {

                User u = auth.login(
                        email.getText(),
                        new String(pass.getPassword())
                );

                if (u == null) {
                    msg("Invalid credentials or account is suspended.");
                } else {
                    currentUser = u;
                    showDashboard();
                }

            } catch (Exception ex) {
                error(ex);
            }
        });

        register.addActionListener(e -> showRegister());

        setContentPane(p);
        revalidate();
        repaint();
    }

    private void showRegister() {

        JPanel p = page("Create your Campus Gigs account");

        JPanel f = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();

        c.insets = new Insets(6, 6, 6, 6);
        c.fill = GridBagConstraints.HORIZONTAL;

        JTextField name = new JTextField(22);
        JTextField email = new JTextField(22);
        JTextField dept = new JTextField(22);
        JTextField block = new JTextField(22);

        JPasswordField pw = new JPasswordField(22);

        JComboBox<UserRole> role = new JComboBox<>(
                new UserRole[]{
                        UserRole.CLIENT,
                        UserRole.FREELANCER
                }
        );

        int y = 0;

        addRow(f, c, y++, "Full name", name);
        addRow(f, c, y++, "Email", email);
        addRow(f, c, y++, "Password", pw);
        addRow(f, c, y++, "Account type", role);
        addRow(f, c, y++, "Department (client)", dept);
        addRow(f, c, y++, "Campus block (client)", block);

        JButton create = new JButton("Register");
        JButton back = new JButton("Back");

        c.gridx = 1;
        c.gridy = y++;
        f.add(create, c);

        c.gridy = y;
        f.add(back, c);

        p.add(f, BorderLayout.CENTER);

        create.addActionListener(e -> {

            try {

                String hash = PasswordHasher.hash(
                        new String(pw.getPassword())
                );

                User u = role.getSelectedItem() == UserRole.CLIENT
                        ? new Client(
                        name.getText().trim(),
                        email.getText().trim(),
                        hash,
                        dept.getText().trim(),
                        block.getText().trim()
                )
                        : new Freelancer(
                        name.getText().trim(),
                        email.getText().trim(),
                        hash
                );

                auth.register(u);

                msg("Registration successful. Please log in.");
                showLogin();

            } catch (Exception ex) {
                error(ex);
            }
        });

        back.addActionListener(e -> showLogin());

        setContentPane(p);
        revalidate();
        repaint();
    }

    private void showDashboard() {

        JPanel p = page(
                "Welcome, " + currentUser.getFullName()
                        + " (" + currentUser.getRole() + ")"
        );

        JTabbedPane tabs = new JTabbedPane();

        JPanel home = new JPanel(new BorderLayout());

        home.add(
                new JLabel(
                        "Your token wallet: " + currentUser.getTokenBalance(),
                        SwingConstants.CENTER
                ),
                BorderLayout.CENTER
        );

        tabs.addTab("Overview", home);

        if (currentUser instanceof Freelancer) {
            tabs.addTab("My profile", profilePanel());
        }

        if (currentUser instanceof Administrator) {
            tabs.addTab("User management", adminPanel());
        }

        p.add(tabs, BorderLayout.CENTER);

        JButton logout = new JButton("Log out");

        logout.addActionListener(e -> {
            currentUser = null;
            showLogin();
        });

        p.add(logout, BorderLayout.SOUTH);

        setContentPane(p);
        revalidate();
        repaint();
    }

    private JPanel profilePanel() {

        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();

        c.insets = new Insets(8, 8, 8, 8);
        c.fill = GridBagConstraints.HORIZONTAL;

        Freelancer f = (Freelancer) currentUser;

        JTextArea bio = new JTextArea(
                f.getBio() == null ? "" : f.getBio(),
                4, 30
        );

        JTextField rate = new JTextField(
                String.valueOf(f.getHourlyRate()), 20
        );

        JTextField skills = new JTextField(
                String.join(
                        ", ",
                        f.getSkills().stream()
                                .map(Skill::getSkillName)
                                .toList()
                ),
                30
        );

        int y = 0;

        addRow(p, c, y++, "Bio", new JScrollPane(bio));
        addRow(p, c, y++, "Hourly rate", rate);
        addRow(p, c, y++, "Skills (comma separated)", skills);

        JButton save = new JButton("Save profile");

        c.gridx = 1;
        c.gridy = y;
        p.add(save, c);

        save.addActionListener(e -> {

            try {

                double r = Double.parseDouble(
                        rate.getText().trim()
                );

                auth.updateFreelancerProfile(
                        f.getUserId(),
                        bio.getText(),
                        r,
                        Arrays.asList(skills.getText().split(","))
                );

                msg("Profile updated.");

            } catch (Exception ex) {
                error(ex);
            }
        });

        return p;
    }

    private JPanel adminPanel() {

        JPanel p = new JPanel(new BorderLayout(8, 8));

        DefaultListModel<User> model = new DefaultListModel<>();

        try {
            auth.getAllUsers().forEach(model::addElement);
        } catch (Exception ex) {
            error(ex);
        }

        JList<User> list = new JList<>(model);

        list.setSelectionMode(
                ListSelectionModel.SINGLE_SELECTION
        );

        list.setCellRenderer((l, v, i, s, focus) ->
                new JLabel(
                        v.getUserId() + " | " +
                                v.getFullName() + " | " +
                                v.getEmail() + " | " +
                                v.getRole() + " | " +
                                (v.isActive() ? "Active" : "Suspended")
                )
        );

        p.add(new JScrollPane(list), BorderLayout.CENTER);

        JPanel buttons = new JPanel();

        JButton suspend = new JButton("Suspend");
        JButton activate = new JButton("Reactivate");
        JButton refresh = new JButton("Refresh");

        buttons.add(suspend);
        buttons.add(activate);
        buttons.add(refresh);

        p.add(buttons, BorderLayout.SOUTH);

        suspend.addActionListener(
                e -> changeStatus(list, model, false)
        );

        activate.addActionListener(
                e -> changeStatus(list, model, true)
        );

        refresh.addActionListener(e -> {

            model.clear();

            try {
                auth.getAllUsers().forEach(model::addElement);
            } catch (Exception ex) {
                error(ex);
            }
        });

        return p;
    }

    private void changeStatus(
            JList<User> list,
            DefaultListModel<User> model,
            boolean active
    ) {

        User u = list.getSelectedValue();

        if (u == null) {
            msg("Select a user first.");
            return;
        }

        if (u.getUserId() == currentUser.getUserId()) {
            msg("You cannot change your own account status.");
            return;
        }

        try {

            auth.toggleUserSuspension(u.getUserId(), active);
            u.setActive(active);

            list.repaint();

            msg("User status updated.");

        } catch (Exception ex) {
            error(ex);
        }
    }

    private void addRow(
            JPanel p,
            GridBagConstraints c,
            int y,
            String label,
            Component input
    ) {

        c.gridx = 0;
        c.gridy = y;
        c.weightx = 0;

        p.add(new JLabel(label), c);

        c.gridx = 1;
        c.weightx = 1;

        p.add(input, c);
    }

    private void msg(String s) {
        JOptionPane.showMessageDialog(this, s);
    }

    private void error(Exception e) {
        msg(e.getMessage() == null ? e.toString() : e.getMessage());
    }
}

