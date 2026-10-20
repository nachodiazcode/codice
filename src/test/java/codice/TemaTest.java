package codice;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.awt.Font;
import java.io.InputStream;
import org.fife.ui.rsyntaxtextarea.Theme;
import org.junit.jupiter.api.Test;

class TemaTest {
    @Test
    void elTemaTintaSePuedeLeer() throws Exception {
        try (InputStream in = TemaTest.class.getResourceAsStream("/codice/tema.xml")) {
            assertNotNull(in);
            Theme tema = Theme.load(in, new Font(Font.MONOSPACED, Font.PLAIN, 14));
            assertNotNull(tema.bgColor);
            assertNotNull(tema.scheme);
            assertNotNull(tema.scheme.getStyle(org.fife.ui.rsyntaxtextarea.Token.RESERVED_WORD).foreground);
        }
    }
}
