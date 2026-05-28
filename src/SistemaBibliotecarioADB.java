import javax.swing.*;
import java.awt.*;
import java.sql.*;

public class SistemaBibliotecarioADB {

    //Conexión a la base de datos

    static class ConexionBD {
        private static final String URL = "jdbc:mysql://localhost:3306/BibliotecaADB";
        private static final String USER = "root"; //usuario de MySQL
        private static final String PASS = "";     //contraseña de MySQL

        public static Connection conectar() {
            try {
                return DriverManager.getConnection(URL, USER, PASS);
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(null, "Error de conexión: " + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                return null;
            }
        }
    }

    // Módulo Encargados
    static class ModuloEncargados {

        public static void registrarUsuario(String nombre, String password, String rol) {
            String sql = "INSERT INTO Usuarios (nombre, password, rol) VALUES (?, ?, ?)";
            try (Connection conn = ConexionBD.conectar();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, nombre);
                pstmt.setString(2, password);
                pstmt.setString(3, rol);
                pstmt.executeUpdate();
                JOptionPane.showMessageDialog(null, "Usuario registrado con éxito.");
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(null, "Error: " + e.getMessage());
            }
        }

        public static void ingresarDocumento(String titulo, String tipo, String ubicacion, int ejemplares) {
            String sql = "INSERT INTO Documentos (titulo, tipo, ubicacion_fisica, ejemplares_totales, ejemplares_disponibles) VALUES (?, ?, ?, ?, ?)";
            try (Connection conn = ConexionBD.conectar();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, titulo);
                pstmt.setString(2, tipo);
                pstmt.setString(3, ubicacion);
                pstmt.setInt(4, ejemplares);
                pstmt.setInt(5, ejemplares); 
                pstmt.executeUpdate();
                JOptionPane.showMessageDialog(null, "Documento ingresado con éxito.");
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(null, "Error: " + e.getMessage());
            }
        }

        public static void realizarPrestamo(int idUsuario, int idDocumento) {
            try (Connection conn = ConexionBD.conectar()) {
                conn.setAutoCommit(false); 

                // validación de mora

                String checkMora = "SELECT tiene_mora FROM Usuarios WHERE id_usuario = ?";
                try (PreparedStatement psMora = conn.prepareStatement(checkMora)) {
                    psMora.setInt(1, idUsuario);
                    ResultSet rsMora = psMora.executeQuery();
                    if (rsMora.next() && rsMora.getBoolean("tiene_mora")) {
                        JOptionPane.showMessageDialog(null, "El usuario tiene mora. No puede realizar préstamos.");
                        return;
                    }
                }

                // validación documento disponible
                String checkStock = "SELECT ejemplares_disponibles FROM Documentos WHERE id_documento = ?";
                try (PreparedStatement psStock = conn.prepareStatement(checkStock)) {
                    psStock.setInt(1, idDocumento);
                    ResultSet rsStock = psStock.executeQuery();
                    if (rsStock.next() && rsStock.getInt("ejemplares_disponibles") <= 0) {
                        JOptionPane.showMessageDialog(null, "No hay ejemplares disponibles.");
                        return;
                    }
                }

                // Registro del préstamo
                String insertPrestamo = "INSERT INTO Prestamos (id_usuario, id_documento, fecha_prestamo, fecha_devolucion_esperada) VALUES (?, ?, CURDATE(), DATE_ADD(CURDATE(), INTERVAL 7 DAY))";
                try (PreparedStatement psPrestamo = conn.prepareStatement(insertPrestamo)) {
                    psPrestamo.setInt(1, idUsuario);
                    psPrestamo.setInt(2, idDocumento);
                    psPrestamo.executeUpdate();
                }

                // Actualización del inventario
                String updateStock = "UPDATE Documentos SET ejemplares_disponibles = ejemplares_disponibles - 1 WHERE id_documento = ?";
                try (PreparedStatement psUpdate = conn.prepareStatement(updateStock)) {
                    psUpdate.setInt(1, idDocumento);
                    psUpdate.executeUpdate();
                }

                conn.commit();
                JOptionPane.showMessageDialog(null, "Préstamo realizado con éxito.");

            } catch (SQLException e) {
                JOptionPane.showMessageDialog(null, "Error en el préstamo: " + e.getMessage());
            }
        }
    }

    // Interfaz grafica
    
    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch (Exception e) {}

        // VENTANA DE LOGIN 
        JFrame loginFrame = new JFrame("Inicio de Sesión - Biblioteca ADB");
        loginFrame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        loginFrame.setSize(350, 200);
        loginFrame.setLocationRelativeTo(null);
        loginFrame.setLayout(new GridLayout(3, 2, 10, 10));
        ((JPanel)loginFrame.getContentPane()).setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JTextField txtUsuario = new JTextField();
        JPasswordField txtPass = new JPasswordField();
        JButton btnIngresar = new JButton("Ingresar");

        loginFrame.add(new JLabel("Usuario (Nombre):"));
        loginFrame.add(txtUsuario);
        loginFrame.add(new JLabel("Contraseña:"));
        loginFrame.add(txtPass);
        loginFrame.add(new JLabel("")); 
        loginFrame.add(btnIngresar);

        btnIngresar.addActionListener(e -> {
            String usuario = txtUsuario.getText();
            String password = new String(txtPass.getPassword());

            // Validar en la base de datos
            String sql = "SELECT rol FROM Usuarios WHERE nombre = ? AND password = ?";
            try (Connection conn = ConexionBD.conectar();
                 PreparedStatement pstmt = conn.prepareStatement(sql)) {
                
                pstmt.setString(1, usuario);
                pstmt.setString(2, password);
                ResultSet rs = pstmt.executeQuery();

                if (rs.next()) {
                    String rol = rs.getString("rol");
                    JOptionPane.showMessageDialog(loginFrame, "Bienvenido " + usuario + " (" + rol + ")");
                    loginFrame.dispose(); // Cierra el Login

                    if (rol.equals("Administrador")) {
                        mostrarModuloEncargados(); // Abre el módulo completo
                    } else {
                        JOptionPane.showMessageDialog(null, "El módulo para " + rol + " está en construcción.");
                    }
                } else {
                    JOptionPane.showMessageDialog(loginFrame, "Credenciales incorrectas.", "Error", JOptionPane.ERROR_MESSAGE);
                }
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(loginFrame, "Error de BD: " + ex.getMessage());
            }
        });

        loginFrame.setVisible(true);
    }

    // VENTANA PRINCIPAL ADMIN
    public static void mostrarModuloEncargados() {
        JFrame frame = new JFrame("Sistema Bibliotecario ADB - Módulo Encargados");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(600, 400);
        frame.setLocationRelativeTo(null);

        JTabbedPane tabbedPane = new JTabbedPane();

        // Pestaña registro de usuarios
        JPanel panelUsuarios = new JPanel(new GridLayout(4, 2, 10, 10));
        panelUsuarios.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        JTextField txtNombre = new JTextField();
        JPasswordField txtPassword = new JPasswordField();
        JComboBox<String> cbRoles = new JComboBox<>(new String[]{"Administrador", "Profesor", "Alumno"});
        JButton btnGuardarUsuario = new JButton("Registrar Usuario");
        panelUsuarios.add(new JLabel("Nombre Completo:")); panelUsuarios.add(txtNombre);
        panelUsuarios.add(new JLabel("Contraseña:")); panelUsuarios.add(txtPassword);
        panelUsuarios.add(new JLabel("Privilegio/Rol:")); panelUsuarios.add(cbRoles);
        panelUsuarios.add(new JLabel("")); panelUsuarios.add(btnGuardarUsuario);

        btnGuardarUsuario.addActionListener(e -> {
            ModuloEncargados.registrarUsuario(txtNombre.getText(), new String(txtPassword.getPassword()), cbRoles.getSelectedItem().toString());
            txtNombre.setText(""); txtPassword.setText("");
        });

        // Pestaña registro de ejemplares/documentos
        JPanel panelDocs = new JPanel(new GridLayout(5, 2, 10, 10));
        panelDocs.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        JTextField txtTitulo = new JTextField();
        JComboBox<String> cbTipo = new JComboBox<>(new String[]{"Libro", "Revista", "CD", "Tesis"});
        JTextField txtUbicacion = new JTextField();
        JSpinner spEjemplares = new JSpinner(new SpinnerNumberModel(1, 1, 100, 1));
        JButton btnGuardarDoc = new JButton("Ingresar Documento");
        panelDocs.add(new JLabel("Título:")); panelDocs.add(txtTitulo);
        panelDocs.add(new JLabel("Tipo de Documento:")); panelDocs.add(cbTipo);
        panelDocs.add(new JLabel("Ubicación Física:")); panelDocs.add(txtUbicacion);
        panelDocs.add(new JLabel("Cantidad de Ejemplares:")); panelDocs.add(spEjemplares);
        panelDocs.add(new JLabel("")); panelDocs.add(btnGuardarDoc);

        btnGuardarDoc.addActionListener(e -> {
            ModuloEncargados.ingresarDocumento(txtTitulo.getText(), cbTipo.getSelectedItem().toString(), txtUbicacion.getText(), (Integer) spEjemplares.getValue());
            txtTitulo.setText(""); txtUbicacion.setText(""); spEjemplares.setValue(1);
        });

        // Pestaña control de préstamos
        JPanel panelPrestamos = new JPanel(new GridLayout(3, 2, 10, 10));
        panelPrestamos.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        JTextField txtIdUsuario = new JTextField();
        JTextField txtIdDoc = new JTextField();
        JButton btnPrestar = new JButton("Realizar Préstamo");
        panelPrestamos.add(new JLabel("ID del Usuario:")); panelPrestamos.add(txtIdUsuario);
        panelPrestamos.add(new JLabel("ID del Documento:")); panelPrestamos.add(txtIdDoc);
        panelPrestamos.add(new JLabel("")); panelPrestamos.add(btnPrestar);

        btnPrestar.addActionListener(e -> {
            try {
                int idUser = Integer.parseInt(txtIdUsuario.getText());
                int idDoc = Integer.parseInt(txtIdDoc.getText());
                ModuloEncargados.realizarPrestamo(idUser, idDoc);
                txtIdUsuario.setText(""); txtIdDoc.setText("");
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(frame, "Ingrese IDs numéricos válidos.");
            }
        });

        // Agregar pestañas
        tabbedPane.addTab("Gestión Usuarios", panelUsuarios);
        tabbedPane.addTab("Ingreso de Documentos", panelDocs);
        tabbedPane.addTab("Control de Préstamos", panelPrestamos);

        frame.add(tabbedPane);
        frame.setVisible(true);
    }
}
