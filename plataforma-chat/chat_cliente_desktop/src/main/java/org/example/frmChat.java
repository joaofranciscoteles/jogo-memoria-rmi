/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/GUIForms/JFrame.java to edit this template
 */
package org.example;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.awt.event.KeyEvent;
import java.util.UUID;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.text.html.HTMLDocument;
import javax.swing.text.html.HTMLEditorKit;


/**
 *
 * @author joao paulo
 */
public class frmChat extends javax.swing.JFrame {

    private static final java.util.logging.Logger logger = java.util.logging.Logger.getLogger(frmChat.class.getName());
    public String message = "";

    // Id da última mensagem desenhada: só redesenha a conversa quando algo mudou
    private String ultimaMensagemExibida = "";
    // Espaço próprio para a publicidade (fora do GUI Builder: montado no construtor)
    private final javax.swing.JLabel lblPublicidade = new javax.swing.JLabel("Aguardando publicidade...", javax.swing.SwingConstants.CENTER);
    private final javax.swing.JLabel lblStatus = new javax.swing.JLabel(" ");

    /**
     * Creates new form frmChat
     */
    public frmChat() {
        initComponents();
        emojiPopupMenu.add(emojiTabbedPane);
        montarAreaPublicidade();
        // Figurinhas centralizadas no servidor Web; JEditorPane carrega via HTTP.
        try {
            ((HTMLDocument) edtConversa.getDocument())
                .setBase(new java.net.URL(Conexao.servidorWeb() + "/figurinhas/"));
        } catch (java.net.MalformedURLException ignored) {}

        // Polling do histórico: pedido LISTAR em JSON a cada 2 s, com failover A -> B
        Thread.ofVirtual().start(() -> {
            try {
                while(true){
                    try {
                        JsonObject pedido = new JsonObject();
                        pedido.addProperty("tipo", "LISTAR");
                        pedido.addProperty("remetente", util.nickname);
                        JsonObject resposta = Conexao.requisitar(pedido, Conexao.PORTA_ENVIO);
                        if ("HISTORICO".equals(Conexao.texto(resposta, "tipo"))) {
                            JsonArray mensagens = resposta.getAsJsonArray("mensagens");
                            SwingUtilities.invokeLater(() -> exibirHistorico(mensagens));
                        }
                        String status = "Conectado ao middleware " + Conexao.middlewareAtual()
                            + " (TLS) — " + util.nickname;
                        SwingUtilities.invokeLater(() -> {
                            lblStatus.setText(status);
                            setTitle("Chat — middleware " + Conexao.middlewareAtual());
                            sendButton.setEnabled(true);
                        });
                    } catch (Exception e) {
                        // Os dois middlewares (A e B) estão fora do ar
                        SwingUtilities.invokeLater(() -> {
                            edtConversa.setText("<center><h2>Servidor em manutenção</h2></center>");
                            ultimaMensagemExibida = "";
                            lblStatus.setText("Middlewares A e B indisponíveis — tentando novamente...");
                            sendButton.setEnabled(false);
                        });
                    }
                    Thread.sleep(2000);
                }
            } catch (Exception e) {
                enviarErroParaLog("DESKTOP", "frmChat:threadPolling", e);
                JOptionPane.showMessageDialog(null, "erro na thread: " + e.getMessage());
            }
        });

        // Publicidade sincronizada: aviso multicast -> baixa a imagem do servidor Web por HTTP
        Thread.ofVirtual().start(new Publicidade(this::exibirPublicidade));
    }

    // Coloca o espaço da publicidade à direita e a barra de status embaixo,
    // em volta do layout gerado pelo NetBeans (que continua intacto).
    private void montarAreaPublicidade() {
        java.awt.Container conteudoGerado = getContentPane();
        javax.swing.JPanel principal = new javax.swing.JPanel(new java.awt.BorderLayout());
        principal.add(conteudoGerado, java.awt.BorderLayout.CENTER);

        lblPublicidade.setPreferredSize(new java.awt.Dimension(260, 260));
        lblPublicidade.setBorder(javax.swing.BorderFactory.createTitledBorder("Publicidade"));
        principal.add(lblPublicidade, java.awt.BorderLayout.EAST);

        lblStatus.setBorder(javax.swing.BorderFactory.createEmptyBorder(4, 10, 4, 10));
        principal.add(lblStatus, java.awt.BorderLayout.SOUTH);

        setContentPane(principal);
        setMinimumSize(new java.awt.Dimension(1360, 600));
        pack();
    }

    private void exibirPublicidade(String url) {
        try {
            // ImageIcon carrega a imagem por HTTP; GIFs animados continuam animados
            javax.swing.ImageIcon imagem = new javax.swing.ImageIcon(new java.net.URL(url));
            java.awt.Image ajustada = imagem.getImage();
            if (imagem.getIconWidth() > 240 || imagem.getIconHeight() > 220) {
                ajustada = imagem.getImage().getScaledInstance(240, 220, java.awt.Image.SCALE_DEFAULT);
            }
            javax.swing.ImageIcon icone = new javax.swing.ImageIcon(ajustada);
            SwingUtilities.invokeLater(() -> {
                lblPublicidade.setText("");
                lblPublicidade.setIcon(icone);
            });
        } catch (Exception e) {
            enviarErroParaLog("DESKTOP", "frmChat:exibirPublicidade", e);
        }
    }

    // Monta o HTML da conversa a partir das mensagens JSON (texto do usuário sempre escapado)
    private void exibirHistorico(JsonArray mensagens) {
        String ultimoId = mensagens.isEmpty() ? "-" :
            Conexao.texto(mensagens.get(mensagens.size() - 1).getAsJsonObject(), "id") + mensagens.size();
        if (ultimoId.equals(ultimaMensagemExibida)) return;
        ultimaMensagemExibida = ultimoId;

        StringBuilder html = new StringBuilder();
        for (int i = 0; i < mensagens.size(); i++) {
            html.append(mensagemParaHtml(mensagens.get(i).getAsJsonObject()));
        }
        try {
            HTMLDocument doc = (HTMLDocument) edtConversa.getDocument();
            HTMLEditorKit kit = (HTMLEditorKit) edtConversa.getEditorKit();
            edtConversa.setText("");
            kit.insertHTML(doc, doc.getLength(), html.toString(), 0, 0, null);
            edtConversa.setCaretPosition(doc.getLength());
        } catch (Exception e) {
            enviarErroParaLog("DESKTOP", "frmChat:exibirHistorico", e);
        }
    }

    private String mensagemParaHtml(JsonObject m) {
        String figurinhas = Conexao.servidorWeb() + "/figurinhas/";
        StringBuilder sb = new StringBuilder();
        sb.append("<img src='").append(figurinhas).append(arquivoSeguro(Conexao.texto(m, "avatar"), "neutralIcon.png"))
          .append("' width='20' height='20'>");
        sb.append("<font color='").append(escapar(Conexao.texto(m, "cor"))).append("'> ")
          .append(escapar(Conexao.texto(m, "remetente"))).append(" </font>");
        sb.append("<font size='2' color='gray'>[").append(escapar(Conexao.texto(m, "plataforma")))
          .append(" via ").append(escapar(Conexao.texto(m, "middleware"))).append("]</font>");
        String conteudo = Conexao.texto(m, "conteudo");
        switch (Conexao.texto(m, "modo")) {
            case "Grita" -> sb.append("<b><i><u> GRITA: </u></i></b><font color='tomato' size='4'>")
                              .append(escapar(conteudo.toUpperCase())).append("</font>");
            case "Xinga" -> sb.append("<i> xinga: </i><font color='black' size='4'>")
                              .append(escapar(conteudo)).append("</font>");
            case "Gif"   -> sb.append("<b> Envia: </b><br><img src='").append(figurinhas).append("gifs/")
                              .append(arquivoSeguro(conteudo, "coracao.gif")).append("'>");
            default      -> sb.append("<b> Fala: </b>").append(escapar(conteudo));
        }
        sb.append("<br>");
        return sb.toString();
    }

    private static String escapar(String valor) {
        return valor.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                    .replace("\"", "&quot;").replace("'", "&#39;");
    }

    // Nome de arquivo de imagem sem barras nem caracteres especiais (evita injeção de caminho)
    private static String arquivoSeguro(String nome, String padrao) {
        return nome.matches("[A-Za-z0-9_.-]{1,60}") ? nome : padrao;
    }

    public void generateAndSendMessage() {
        String texto = textMessage.getText();
        if (texto.isBlank()) {
            return;
        }
        // Atalhos de emoji convertidos antes de enviar
        texto = texto.replace(":-)", "😁").replace(";-)", "😜").replace(":-(", "😔");

        String modo = switch (modeComboBox.getSelectedItem().toString()) {
            case "Gritar" -> "Grita";
            case "Xingar" -> "Xinga";
            default -> "Fala";
        };
        this.sendMessage(modo, texto);
        textMessage.setText("");
    }

    public void generateAndSendGif(String gif) {
        this.sendMessage("Gif", gif);
    }

    // Monta a mensagem no formato JSON do protocolo e envia (pedido ENVIAR)
    public void sendMessage(String modo, String conteudo) {
        if (!sendButton.isEnabled()) {
            return;
        }
        JsonObject pedido = new JsonObject();
        pedido.addProperty("tipo", "ENVIAR");
        pedido.addProperty("id", UUID.randomUUID().toString()); // identificador único: evita duplicação
        pedido.addProperty("remetente", util.nickname);
        pedido.addProperty("destinatario", "TODOS");
        pedido.addProperty("plataforma", "DESKTOP");
        pedido.addProperty("cor", util.color);
        pedido.addProperty("avatar", util.avatar);
        pedido.addProperty("modo", modo);
        pedido.addProperty("conteudo", conteudo);
        pedido.addProperty("dataHora", java.time.LocalDateTime.now().toString());
        this.message = Conexao.gson.toJson(pedido);

        Thread.ofVirtual().start(() -> {
            try {
                // Se o middleware cair entre o envio e a resposta, reenviar o mesmo id é seguro
                JsonObject resposta = Conexao.requisitar(pedido, Conexao.PORTA_RECEPCAO);
                if ("ERRO".equals(Conexao.texto(resposta, "tipo"))) {
                    JOptionPane.showMessageDialog(null, "Mensagem recusada: " + Conexao.texto(resposta, "motivo"));
                }
            } catch (Exception e) {
                enviarErroParaLog("DESKTOP", "frmChat:sendMessage", e);
                JOptionPane.showMessageDialog(null, "Erro cliente ao enviar: " + e.getMessage());
            }
        });
    }

    // Envia exceções capturadas para o coletor de logs centralizado no middleware.
    // O coletor (porta 6660) grava em client_desktop_errors.log no servidor.
    private void enviarErroParaLog(String tipo, String classeMetodo, Exception e) {
        try {
            JsonObject log = new JsonObject();
            log.addProperty("tipo", "LOG");
            log.addProperty("plataforma", tipo);
            log.addProperty("computador", java.net.InetAddress.getLocalHost().getHostName());
            log.addProperty("ip", java.net.InetAddress.getLocalHost().getHostAddress());
            log.addProperty("classeMetodo", classeMetodo);
            log.addProperty("mensagem", e.getMessage() != null ? e.getMessage() : e.getClass().getName());
            Conexao.requisitar(log, Conexao.PORTA_LOGS);
        } catch (Exception ignored) {
            // Falha silenciosa: log collector pode estar inativo
        }
    }
    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        emojiPopupMenu = new javax.swing.JPopupMenu();
        emojiTabbedPane = new javax.swing.JTabbedPane();
        emojiPanel = new javax.swing.JPanel();
        smileEmojiButton = new javax.swing.JButton();
        winkEmojiButton = new javax.swing.JButton();
        sadEmojiButton = new javax.swing.JButton();
        heartEmojiButton = new javax.swing.JButton();
        moneyEmojiButton = new javax.swing.JButton();
        kissEmojiButton = new javax.swing.JButton();
        laughEmojiButton = new javax.swing.JButton();
        loveEmojiButton = new javax.swing.JButton();
        coolEmojiButton = new javax.swing.JButton();
        cryEmojiButton = new javax.swing.JButton();
        likeEmojiButton = new javax.swing.JButton();
        partyEmojiButton = new javax.swing.JButton();
        gifPanel = new javax.swing.JPanel();
        heartGifButton = new javax.swing.JButton();
        moneyGifButton = new javax.swing.JButton();
        kissGifButton = new javax.swing.JButton();
        mensageLabel = new javax.swing.JLabel();
        textMessage = new javax.swing.JTextField();
        modeLabel = new javax.swing.JLabel();
        modeComboBox = new javax.swing.JComboBox<>();
        emojiLabel = new javax.swing.JLabel();
        emojiButton = new javax.swing.JButton();
        sendButton = new javax.swing.JButton();
        scrConversa = new javax.swing.JScrollPane();
        edtConversa = new javax.swing.JEditorPane();

        emojiPanel.setLayout(new java.awt.GridLayout(3, 4));

        smileEmojiButton.setFont(new java.awt.Font("Dialog", 0, 18)); // NOI18N
        smileEmojiButton.setText("😁");
        smileEmojiButton.addActionListener(this::selectEmojiActionPerformed);
        emojiPanel.add(smileEmojiButton);

        winkEmojiButton.setFont(new java.awt.Font("Dialog", 0, 18)); // NOI18N
        winkEmojiButton.setText("😜");
        winkEmojiButton.addActionListener(this::selectEmojiActionPerformed);
        emojiPanel.add(winkEmojiButton);

        sadEmojiButton.setFont(new java.awt.Font("Dialog", 0, 18)); // NOI18N
        sadEmojiButton.setText("😔");
        sadEmojiButton.addActionListener(this::selectEmojiActionPerformed);
        emojiPanel.add(sadEmojiButton);

        heartEmojiButton.setFont(new java.awt.Font("Dialog", 0, 18)); // NOI18N
        heartEmojiButton.setText("❤");
        heartEmojiButton.addActionListener(this::selectEmojiActionPerformed);
        emojiPanel.add(heartEmojiButton);

        moneyEmojiButton.setFont(new java.awt.Font("Dialog", 0, 18)); // NOI18N
        moneyEmojiButton.setText("💰");
        moneyEmojiButton.addActionListener(this::selectEmojiActionPerformed);
        emojiPanel.add(moneyEmojiButton);

        kissEmojiButton.setFont(new java.awt.Font("Dialog", 0, 18)); // NOI18N
        kissEmojiButton.setText("😘");
        kissEmojiButton.addActionListener(this::selectEmojiActionPerformed);
        emojiPanel.add(kissEmojiButton);

        laughEmojiButton.setFont(new java.awt.Font("Dialog", 0, 18)); // NOI18N
        laughEmojiButton.setText("😂");
        laughEmojiButton.addActionListener(this::selectEmojiActionPerformed);
        emojiPanel.add(laughEmojiButton);

        loveEmojiButton.setFont(new java.awt.Font("Dialog", 0, 18)); // NOI18N
        loveEmojiButton.setText("😍");
        loveEmojiButton.addActionListener(this::selectEmojiActionPerformed);
        emojiPanel.add(loveEmojiButton);

        coolEmojiButton.setFont(new java.awt.Font("Dialog", 0, 18)); // NOI18N
        coolEmojiButton.setText("😎");
        coolEmojiButton.addActionListener(this::selectEmojiActionPerformed);
        emojiPanel.add(coolEmojiButton);

        cryEmojiButton.setFont(new java.awt.Font("Dialog", 0, 18)); // NOI18N
        cryEmojiButton.setText("😢");
        cryEmojiButton.addActionListener(this::selectEmojiActionPerformed);
        emojiPanel.add(cryEmojiButton);

        likeEmojiButton.setFont(new java.awt.Font("Dialog", 0, 18)); // NOI18N
        likeEmojiButton.setText("👍");
        likeEmojiButton.addActionListener(this::selectEmojiActionPerformed);
        emojiPanel.add(likeEmojiButton);

        partyEmojiButton.setFont(new java.awt.Font("Dialog", 0, 18)); // NOI18N
        partyEmojiButton.setText("🎉");
        partyEmojiButton.addActionListener(this::selectEmojiActionPerformed);
        emojiPanel.add(partyEmojiButton);

        emojiTabbedPane.addTab("Emojis", emojiPanel);

        gifPanel.setLayout(new java.awt.GridLayout(1, 3));

        heartGifButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/org/example/images/gifs/coracao.gif"))); // NOI18N
        heartGifButton.addActionListener(this::heartGifButtonActionPerformed);
        gifPanel.add(heartGifButton);

        moneyGifButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/org/example/images/gifs/dinheiro.gif"))); // NOI18N
        moneyGifButton.addActionListener(this::moneyGifButtonActionPerformed);
        gifPanel.add(moneyGifButton);

        kissGifButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/org/example/images/gifs/beijo.gif"))); // NOI18N
        kissGifButton.addActionListener(this::kissGifButtonActionPerformed);
        gifPanel.add(kissGifButton);

        emojiTabbedPane.addTab("GIFs", gifPanel);

        setDefaultCloseOperation(javax.swing.WindowConstants.EXIT_ON_CLOSE);
        setMinimumSize(new java.awt.Dimension(1099, 568));

        mensageLabel.setFont(new java.awt.Font("DejaVu Sans Mono", 0, 18)); // NOI18N
        mensageLabel.setText(" Message");
        mensageLabel.setBorder(javax.swing.BorderFactory.createBevelBorder(javax.swing.border.BevelBorder.RAISED, null, null, java.awt.Color.black, java.awt.Color.black));

        textMessage.setBorder(javax.swing.BorderFactory.createBevelBorder(javax.swing.border.BevelBorder.RAISED, null, null, java.awt.Color.black, java.awt.Color.black));
        textMessage.addActionListener(this::textMessageActionPerformed);
        textMessage.addKeyListener(new java.awt.event.KeyAdapter() {
            public void keyPressed(java.awt.event.KeyEvent evt) {
                textMessageKeyPressed(evt);
            }
        });

        modeLabel.setFont(new java.awt.Font("DejaVu Sans Mono", 0, 18)); // NOI18N
        modeLabel.setText("  Mode");
        modeLabel.setBorder(javax.swing.BorderFactory.createBevelBorder(javax.swing.border.BevelBorder.RAISED, null, null, java.awt.Color.black, java.awt.Color.black));

        modeComboBox.setModel(new javax.swing.DefaultComboBoxModel<>(new String[] { "Falar", "Gritar", "Xingar", " " }));
        modeComboBox.addActionListener(this::modeComboBoxActionPerformed);

        emojiLabel.setFont(new java.awt.Font("DejaVu Sans Mono", 0, 18)); // NOI18N
        emojiLabel.setText("  Emoji");
        emojiLabel.setBorder(javax.swing.BorderFactory.createBevelBorder(javax.swing.border.BevelBorder.RAISED, null, null, java.awt.Color.black, java.awt.Color.black));

        emojiButton.setFont(new java.awt.Font("Dialog", 0, 18)); // NOI18N
        emojiButton.setText("😁");
        emojiButton.setBorder(javax.swing.BorderFactory.createBevelBorder(javax.swing.border.BevelBorder.RAISED, null, null, java.awt.Color.black, java.awt.Color.black));
        emojiButton.addActionListener(this::emojiButtonActionPerformed);

        sendButton.setBackground(new java.awt.Color(37, 211, 102));
        sendButton.setFont(new java.awt.Font("DejaVu Sans Mono", 0, 18)); // NOI18N
        sendButton.setText("Send");
        sendButton.setBorder(javax.swing.BorderFactory.createBevelBorder(javax.swing.border.BevelBorder.RAISED, null, null, java.awt.Color.black, java.awt.Color.black));
        sendButton.addActionListener(this::sendButtonActionPerformed);

        edtConversa.setEditable(false);
        edtConversa.setContentType("text/html"); // NOI18N
        scrConversa.setViewportView(edtConversa);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(getContentPane());
        getContentPane().setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.TRAILING)
                    .addComponent(scrConversa, javax.swing.GroupLayout.PREFERRED_SIZE, 1078, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addGroup(layout.createSequentialGroup()
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addComponent(mensageLabel, javax.swing.GroupLayout.DEFAULT_SIZE, 119, Short.MAX_VALUE)
                            .addComponent(modeLabel, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE))
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING, false)
                            .addGroup(layout.createSequentialGroup()
                                .addComponent(modeComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, 89, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(70, 70, 70)
                                .addComponent(emojiLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 104, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                                .addComponent(emojiButton, javax.swing.GroupLayout.PREFERRED_SIZE, 108, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(126, 126, 126)
                                .addComponent(sendButton, javax.swing.GroupLayout.PREFERRED_SIZE, 167, javax.swing.GroupLayout.PREFERRED_SIZE)
                                .addGap(0, 263, Short.MAX_VALUE))
                            .addComponent(textMessage))))
                .addContainerGap(15, Short.MAX_VALUE))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addComponent(scrConversa, javax.swing.GroupLayout.PREFERRED_SIZE, 394, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.UNRELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(mensageLabel)
                    .addComponent(textMessage, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE))
                .addGap(35, 35, 35)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(modeLabel)
                    .addComponent(modeComboBox, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(emojiLabel, javax.swing.GroupLayout.PREFERRED_SIZE, 26, javax.swing.GroupLayout.PREFERRED_SIZE)
                    .addComponent(emojiButton)
                    .addComponent(sendButton))
                .addContainerGap(68, Short.MAX_VALUE))
        );

        pack();
    }// </editor-fold>//GEN-END:initComponents

    private void textMessageActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_textMessageActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_textMessageActionPerformed

    private void modeComboBoxActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_modeComboBoxActionPerformed
        // TODO add your handling code here:
    }//GEN-LAST:event_modeComboBoxActionPerformed

    private void sendButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_sendButtonActionPerformed
        this.generateAndSendMessage();
    }//GEN-LAST:event_sendButtonActionPerformed

    private void textMessageKeyPressed(java.awt.event.KeyEvent evt) {//GEN-FIRST:event_textMessageKeyPressed
        if (evt.getKeyCode() == KeyEvent.VK_ENTER) {
            this.generateAndSendMessage();
        }
    }//GEN-LAST:event_textMessageKeyPressed

    private void emojiButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_emojiButtonActionPerformed
        emojiPopupMenu.show(emojiButton, 0, emojiButton.getHeight());
    }//GEN-LAST:event_emojiButtonActionPerformed

    private void selectEmojiActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_selectEmojiActionPerformed
        JButton emoji = (JButton) evt.getSource();
        textMessage.setText(textMessage.getText() + emoji.getText());
        textMessage.requestFocus();
    }//GEN-LAST:event_selectEmojiActionPerformed

    private void heartGifButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_heartGifButtonActionPerformed
        this.generateAndSendGif("coracao.gif");
        emojiPopupMenu.setVisible(false);
    }//GEN-LAST:event_heartGifButtonActionPerformed

    private void moneyGifButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_moneyGifButtonActionPerformed
        this.generateAndSendGif("dinheiro.gif");
        emojiPopupMenu.setVisible(false);
    }//GEN-LAST:event_moneyGifButtonActionPerformed

    private void kissGifButtonActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_kissGifButtonActionPerformed
        this.generateAndSendGif("beijo.gif");
        emojiPopupMenu.setVisible(false);
    }//GEN-LAST:event_kissGifButtonActionPerformed

    /**
     * @param args the command line arguments
     */
    public static void main(String args[]) {
        /* Set the Nimbus look and feel */
        //<editor-fold defaultstate="collapsed" desc=" Look and feel setting code (optional) ">
        /* If Nimbus (introduced in Java SE 6) is not available, stay with the default look and feel.
         * For details see http://download.oracle.com/javase/tutorial/uiswing/lookandfeel/plaf.html 
         */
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
        //</editor-fold>

        /* Create and display the form */
        java.awt.EventQueue.invokeLater(() -> new frmChat().setVisible(true));
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton coolEmojiButton;
    private javax.swing.JButton cryEmojiButton;
    private javax.swing.JEditorPane edtConversa;
    private javax.swing.JButton emojiButton;
    private javax.swing.JLabel emojiLabel;
    private javax.swing.JPanel emojiPanel;
    private javax.swing.JPopupMenu emojiPopupMenu;
    private javax.swing.JTabbedPane emojiTabbedPane;
    private javax.swing.JPanel gifPanel;
    private javax.swing.JButton heartEmojiButton;
    private javax.swing.JButton heartGifButton;
    private javax.swing.JButton kissEmojiButton;
    private javax.swing.JButton kissGifButton;
    private javax.swing.JButton laughEmojiButton;
    private javax.swing.JButton likeEmojiButton;
    private javax.swing.JButton loveEmojiButton;
    private javax.swing.JLabel mensageLabel;
    private javax.swing.JComboBox<String> modeComboBox;
    private javax.swing.JLabel modeLabel;
    private javax.swing.JButton moneyEmojiButton;
    private javax.swing.JButton moneyGifButton;
    private javax.swing.JButton partyEmojiButton;
    private javax.swing.JButton sadEmojiButton;
    private javax.swing.JScrollPane scrConversa;
    private javax.swing.JButton sendButton;
    private javax.swing.JButton smileEmojiButton;
    private javax.swing.JTextField textMessage;
    private javax.swing.JButton winkEmojiButton;
    // End of variables declaration//GEN-END:variables
}
