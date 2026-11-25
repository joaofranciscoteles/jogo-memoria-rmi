import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Gera as imagens das cartas (1.png ... 8.png e verso.png).
 * Uso (na pasta raiz do projeto):
 *   java ferramentas/GerarImagens.java MemoriaCliente/src/main/resources/imagens
 * Pode substituir os PNGs por outras imagens, mantendo os mesmos nomes.
 */
public class GerarImagens {
    static final int T = 200;

    public static void main(String[] args) throws Exception {
        File pasta = new File(args.length > 0 ? args[0] : "imagens");
        pasta.mkdirs();
        Color[] cores = {new Color(231, 76, 60), new Color(46, 204, 113), new Color(52, 152, 219),
            new Color(241, 196, 15), new Color(155, 89, 182), new Color(230, 126, 34),
            new Color(26, 188, 156), new Color(236, 64, 122)};
        for (int v = 1; v <= 8; v++) {
            BufferedImage img = new BufferedImage(T, T, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Color.WHITE);
            g.fillRoundRect(0, 0, T, T, 30, 30);
            g.setColor(cores[v - 1]);
            g.fill(forma(v));
            g.setColor(Color.DARK_GRAY);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 34));
            g.drawString(String.valueOf(v), 12, 40);
            g.dispose();
            ImageIO.write(img, "png", new File(pasta, v + ".png"));
        }
        BufferedImage verso = new BufferedImage(T, T, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = verso.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(60, 90, 160));
        g.fillRoundRect(0, 0, T, T, 30, 30);
        g.setColor(Color.WHITE);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 120));
        g.drawString("?", 65, 145);
        g.dispose();
        ImageIO.write(verso, "png", new File(pasta, "verso.png"));
        System.out.println("Imagens geradas em " + pasta.getAbsolutePath());
    }

    static Shape forma(int v) {
        int m = 40, s = T - 2 * m;
        switch (v) {
            case 1: return new Ellipse2D.Double(m, m, s, s);
            case 2: return new Rectangle2D.Double(m, m, s, s);
            case 3: return poligono(3, 0);
            case 4: return poligono(4, 0);
            case 5: return estrela();
            case 6: return poligono(6, 0);
            case 7: return coracao();
            default: return new Area(new Ellipse2D.Double(m, m, s, s)) {{
                subtract(new Area(new Ellipse2D.Double(m + 30, m + 30, s - 60, s - 60)));
            }};
        }
    }

    static Shape poligono(int lados, double giro) {
        Path2D p = new Path2D.Double();
        double r = 70, cx = T / 2.0, cy = T / 2.0 + 8;
        for (int i = 0; i < lados; i++) {
            double a = -Math.PI / 2 + giro + i * 2 * Math.PI / lados;
            if (i == 0) p.moveTo(cx + r * Math.cos(a), cy + r * Math.sin(a));
            else p.lineTo(cx + r * Math.cos(a), cy + r * Math.sin(a));
        }
        p.closePath();
        return p;
    }

    static Shape estrela() {
        Path2D p = new Path2D.Double();
        double cx = T / 2.0, cy = T / 2.0 + 5;
        for (int i = 0; i < 10; i++) {
            double r = i % 2 == 0 ? 75 : 30;
            double a = -Math.PI / 2 + i * Math.PI / 5;
            if (i == 0) p.moveTo(cx + r * Math.cos(a), cy + r * Math.sin(a));
            else p.lineTo(cx + r * Math.cos(a), cy + r * Math.sin(a));
        }
        p.closePath();
        return p;
    }

    static Shape coracao() {
        Path2D p = new Path2D.Double();
        p.moveTo(100, 165);
        p.curveTo(20, 110, 35, 40, 100, 75);
        p.curveTo(165, 40, 180, 110, 100, 165);
        p.closePath();
        return p;
    }
}
