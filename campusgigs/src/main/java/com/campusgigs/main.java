
package com.campusgigs;

import com.campusgigs.pl.MainDashboardFrame;
import javax.swing.SwingUtilities;

public class main {

    public static void Main(String[] args) {

        SwingUtilities.invokeLater(
                () -> new MainDashboardFrame().setVisible(true)
        );
    }
}
