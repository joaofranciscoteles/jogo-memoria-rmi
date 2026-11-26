package pacote;

import java.io.IOException;
import javax.swing.JOptionPane;

public class frmPainelDeControle extends javax.swing.JFrame {

    private static final java.util.logging.Logger logger =
        java.util.logging.Logger.getLogger(frmPainelDeControle.class.getName());

    public frmPainelDeControle() {
        initComponents();
        // Cria pasta de logs. O histórico não é mais carregado de arquivo: fica no banco MySQL.
        util.criarPastaLogs();
        setTitle("Painel de Controle — Middleware " + util.papel
            + (util.papel.equals("A") ? " (principal)" : " (reserva)")
            + " — " + util.ipDoMiddleware(util.papel));
        // A replicação liga sozinha: o parceiro precisa sempre conseguir entregar as réplicas
        BtnAtivarReplicacao.doClick();
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        // Layout substituído por GridBagLayout para suportar 6 serviços
        // sem dependência do NetBeans Form Editor
        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);
        setTitle("Painel de Controle");

        javax.swing.JPanel painel = new javax.swing.JPanel(new java.awt.GridBagLayout());
        painel.setBorder(javax.swing.BorderFactory.createEmptyBorder(20, 20, 20, 20));

        String[][] servicos = {
            {"Serviço Desktop",    "Clientes desktop Java (porta 6661/6662, TLS + JSON)"},
            {"Serviço Web",        "Clientes Web (porta 6671/6672, TLS + JSON)"},
            {"Serviço Terceiros",  "Clientes Flutter (porta 6681/6682, TLS + JSON)"},
            {"Serviço Publicitário", "Envio de Propagandas em Multicast (239.0.0.10:6668)"},
            {"Serviço de Replicação", "Cópia contínua para o middleware parceiro (porta 6690)"},
            {"Serviço de Logs",    "Coletor de erros dos clientes (porta 6660)"},
        };

        BtnAtivarDesktop    = new javax.swing.JToggleButton("Ativar");
        BtnAtivarWeb        = new javax.swing.JToggleButton("Ativar");
        BtnAtivarTerceiros  = new javax.swing.JToggleButton("Ativar");
        BtnAtivarPublicitario = new javax.swing.JToggleButton("Ativar");
        BtnAtivarReplicacao = new javax.swing.JToggleButton("Ativar");
        BtnAtivarLogs       = new javax.swing.JToggleButton("Ativar");

        javax.swing.JToggleButton[] botoes = {
            BtnAtivarDesktop, BtnAtivarWeb, BtnAtivarTerceiros,
            BtnAtivarPublicitario, BtnAtivarReplicacao, BtnAtivarLogs
        };

        java.awt.GridBagConstraints gbc = new java.awt.GridBagConstraints();
        gbc.insets = new java.awt.Insets(8, 5, 8, 5);
        gbc.anchor = java.awt.GridBagConstraints.WEST;

        for (int i = 0; i < servicos.length; i++) {
            gbc.gridx = 0; gbc.gridy = i; gbc.weightx = 1.0; gbc.fill = java.awt.GridBagConstraints.HORIZONTAL;
            javax.swing.JPanel bloco = new javax.swing.JPanel(new java.awt.GridLayout(2, 1, 0, 2));

            javax.swing.JLabel lblNome = new javax.swing.JLabel(servicos[i][0]);
            lblNome.setFont(new java.awt.Font("Segoe UI", 0, 22));

            javax.swing.JLabel lblDesc = new javax.swing.JLabel(servicos[i][1]);
            lblDesc.setFont(new java.awt.Font("Segoe UI", 0, 10));
            lblDesc.setForeground(new java.awt.Color(180, 0, 0));

            bloco.add(lblNome);
            bloco.add(lblDesc);
            painel.add(bloco, gbc);

            gbc.gridx = 1; gbc.weightx = 0; gbc.fill = java.awt.GridBagConstraints.NONE;
            botoes[i].setFont(new java.awt.Font("Segoe UI", 0, 16));
            botoes[i].setPreferredSize(new java.awt.Dimension(130, 40));
            painel.add(botoes[i], gbc);
        }

        BtnAtivarDesktop.addActionListener(this::BtnAtivarDesktopActionPerformed);
        BtnAtivarWeb.addActionListener(this::BtnAtivarWebActionPerformed);
        BtnAtivarTerceiros.addActionListener(this::BtnAtivarTerceirosActionPerformed);
        BtnAtivarPublicitario.addActionListener(this::BtnAtivarPublicitarioActionPerformed);
        BtnAtivarReplicacao.addActionListener(this::BtnAtivarReplicacaoActionPerformed);
        BtnAtivarLogs.addActionListener(this::BtnAtivarLogsActionPerformed);

        setContentPane(painel);
        setSize(640, 500);
        setLocationRelativeTo(null);
    }// </editor-fold>//GEN-END:initComponents

    private void BtnAtivarDesktopActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnAtivarDesktopActionPerformed
        if (BtnAtivarDesktop.isSelected()) {
            BtnAtivarDesktop.setText("Desativar");
            util.desktopRecepcaoThread = new recepcaoThreads("DESKTOP", util.portaRecepcaoDesktop);
            util.desktopEnvioThread    = new envioThreads("DESKTOP", util.portaEnvioDesktop);
            Thread.ofVirtual().start(util.desktopRecepcaoThread);
            Thread.ofVirtual().start(util.desktopEnvioThread);
        } else {
            int resposta = JOptionPane.showConfirmDialog(null,
                "Deseja parar os serviços para clientes DESKTOP?", "Confirmação",
                JOptionPane.YES_NO_OPTION);
            if (resposta == JOptionPane.YES_OPTION) {
                try {
                    util.desktopRecepcaoThread.fecharServidor();
                    util.desktopEnvioThread.fecharServidor();
                } catch (IOException ex) {
                    ServerErrorLogger.registrar("DESKTOP", "INTERNO", "INTERNO",
                        "frmPainelDeControle:BtnAtivarDesktopActionPerformed", ex.getMessage());
                }
                BtnAtivarDesktop.setText("Ativar");
            } else {
                BtnAtivarDesktop.setSelected(true);
            }
        }
    }//GEN-LAST:event_BtnAtivarDesktopActionPerformed

    private void BtnAtivarWebActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnAtivarWebActionPerformed
        if (BtnAtivarWeb.isSelected()) {
            BtnAtivarWeb.setText("Desativar");
            util.webRecepcaoThread = new recepcaoThreads("WEB", util.portaRecepcaoWeb);
            util.webEnvioThread    = new envioThreads("WEB", util.portaEnvioWeb);
            Thread.ofVirtual().start(util.webRecepcaoThread);
            Thread.ofVirtual().start(util.webEnvioThread);
        } else {
            int resposta = JOptionPane.showConfirmDialog(null,
                "Deseja parar os serviços para clientes WEB?", "Confirmação",
                JOptionPane.YES_NO_OPTION);
            if (resposta == JOptionPane.YES_OPTION) {
                try {
                    util.webRecepcaoThread.fecharServidor();
                    util.webEnvioThread.fecharServidor();
                } catch (IOException ex) {
                    ServerErrorLogger.registrar("WEB", "INTERNO", "INTERNO",
                        "frmPainelDeControle:BtnAtivarWebActionPerformed", ex.getMessage());
                }
                BtnAtivarWeb.setText("Ativar");
            } else {
                BtnAtivarWeb.setSelected(true);
            }
        }
    }//GEN-LAST:event_BtnAtivarWebActionPerformed

    private void BtnAtivarTerceirosActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnAtivarTerceirosActionPerformed
        if (BtnAtivarTerceiros.isSelected()) {
            BtnAtivarTerceiros.setText("Desativar");
            util.terceirosRecepcaoThread = new recepcaoThreads("TERCEIROS", util.portaRecepcaoTerceiros);
            util.terceirosEnvioThread    = new envioThreads("TERCEIROS", util.portaEnvioTerceiros);
            Thread.ofVirtual().start(util.terceirosRecepcaoThread);
            Thread.ofVirtual().start(util.terceirosEnvioThread);
        } else {
            int resposta = JOptionPane.showConfirmDialog(null,
                "Deseja parar os serviços para clientes TERCEIROS (Flutter)?", "Confirmação",
                JOptionPane.YES_NO_OPTION);
            if (resposta == JOptionPane.YES_OPTION) {
                try {
                    util.terceirosRecepcaoThread.fecharServidor();
                    util.terceirosEnvioThread.fecharServidor();
                } catch (IOException ex) {
                    ServerErrorLogger.registrar("TERCEIROS", "INTERNO", "INTERNO",
                        "frmPainelDeControle:BtnAtivarTerceirosActionPerformed", ex.getMessage());
                }
                BtnAtivarTerceiros.setText("Ativar");
            } else {
                BtnAtivarTerceiros.setSelected(true);
            }
        }
    }//GEN-LAST:event_BtnAtivarTerceirosActionPerformed

    private void BtnAtivarPublicitarioActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_BtnAtivarPublicitarioActionPerformed
        if (BtnAtivarPublicitario.isSelected()) {
            BtnAtivarPublicitario.setText("Desativar");
            util.publicidadeThread = new publicidadeThreads();
            Thread.ofVirtual().start(util.publicidadeThread);
        } else {
            util.publicidadeThread.fecharServidor();
            BtnAtivarPublicitario.setText("Ativar");
        }
    }//GEN-LAST:event_BtnAtivarPublicitarioActionPerformed

    private void BtnAtivarReplicacaoActionPerformed(java.awt.event.ActionEvent evt) {
        if (BtnAtivarReplicacao.isSelected()) {
            BtnAtivarReplicacao.setText("Desativar");
            util.replicacaoThread = new replicacaoThreads();
            Thread.ofVirtual().start(util.replicacaoThread);
        } else {
            int resposta = JOptionPane.showConfirmDialog(null,
                "Deseja parar a REPLICAÇÃO? As mensagens do parceiro ficarão pendentes.", "Confirmação",
                JOptionPane.YES_NO_OPTION);
            if (resposta == JOptionPane.YES_OPTION) {
                try {
                    util.replicacaoThread.fecharServidor();
                } catch (IOException ex) {
                    ServerErrorLogger.registrar("INTERNO", "INTERNO", "INTERNO",
                        "frmPainelDeControle:BtnAtivarReplicacaoActionPerformed", ex.getMessage());
                }
                BtnAtivarReplicacao.setText("Ativar");
            } else {
                BtnAtivarReplicacao.setSelected(true);
            }
        }
    }

    private void BtnAtivarLogsActionPerformed(java.awt.event.ActionEvent evt) {
        if (BtnAtivarLogs.isSelected()) {
            BtnAtivarLogs.setText("Desativar");
            util.logColetorThread = new logColetorThreads();
            Thread.ofVirtual().start(util.logColetorThread);
        } else {
            int resposta = JOptionPane.showConfirmDialog(null,
                "Deseja parar o coletor de LOGS?", "Confirmação",
                JOptionPane.YES_NO_OPTION);
            if (resposta == JOptionPane.YES_OPTION) {
                try {
                    util.logColetorThread.fecharServidor();
                } catch (IOException ex) {
                    ServerErrorLogger.registrar("INTERNO", "INTERNO", "INTERNO",
                        "frmPainelDeControle:BtnAtivarLogsActionPerformed", ex.getMessage());
                }
                BtnAtivarLogs.setText("Ativar");
            } else {
                BtnAtivarLogs.setSelected(true);
            }
        }
    }

    // Uso: java -jar Chat_Middleware_Service.jar A   (principal)
    //      java -jar Chat_Middleware_Service.jar B   (reserva)
    public static void main(String args[]) {
        if (args.length > 0 && args[0].trim().equalsIgnoreCase("B")) {
            util.papel = "B";
        }
        util.carregarConfiguracao();
        try {
            for (javax.swing.UIManager.LookAndFeelInfo info : javax.swing.UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    javax.swing.UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException ex) {
            logger.log(java.util.logging.Level.SEVERE, null, ex);
        }

        java.awt.EventQueue.invokeLater(() -> new frmPainelDeControle().setVisible(true));
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JToggleButton BtnAtivarDesktop;
    private javax.swing.JToggleButton BtnAtivarWeb;
    private javax.swing.JToggleButton BtnAtivarTerceiros;
    private javax.swing.JToggleButton BtnAtivarPublicitario;
    private javax.swing.JToggleButton BtnAtivarReplicacao;
    private javax.swing.JToggleButton BtnAtivarLogs;
    // End of variables declaration//GEN-END:variables
}
