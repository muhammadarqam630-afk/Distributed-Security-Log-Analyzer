package com.dsla.desktop.ui;
import javax.swing.*;
import java.nio.file.*;

/** Separate desktop entry point; the existing CLI Main remains unchanged. */
public final class DslaDesktop {
    private DslaDesktop(){}
    public static void main(String[] args){
        if(args.length>1)throw new IllegalArgumentException("Optional argument: repository root");
        Path root=Path.of(args.length==0?".":args[0]).toAbsolutePath().normalize();
        SwingUtilities.invokeLater(()->{Theme.install();try{new DesktopFrame(root).setVisible(true);}catch(RuntimeException e){JOptionPane.showMessageDialog(null,e.getMessage(),"Cannot open DSLA",JOptionPane.ERROR_MESSAGE);}});
    }
}
