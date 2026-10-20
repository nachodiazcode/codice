# Códice

Editor de código de escritorio, hecho en español, para devs y diseñadores que trabajan por su cuenta o en equipo.
Java 17 + Swing, con [RSyntaxTextArea](https://github.com/bobbylight/RSyntaxTextArea) y [FlatLaf](https://www.formdev.com/flatlaf/).

## Lo que trae

- **Editor**: multicursor, ir a definición y símbolos (F12), plegado, archivos grandes, Emmet completo y fragmentos.
- **Tipografía propia**: Códice Mono y Códice Script (derivadas de Victor Mono, licencia OFL).
- **GitHub**: cambios, commit, subir y traer; mensajes sugeridos estilo Conventional Commits; resumen semanal por correo.
- **Tiempo**: pomodoro, medición automática de horas, notas con fecha de entrega y valor por hora en CLP (con boleta de honorarios).
- **Radar de calidad** y **Arquitectura**: detecta problemas, patrones de diseño y anti-patrones del proyecto.
- **Guías paso a paso**: Docker, publicar en AWS, y autonomía en equipo con Jira. Se pueden escribir guías propias en Markdown.
- **Notas**, **cronómetro**, **desafíos de programación**, **pizarra Scrum** y temas.

## Compilar y abrir

Necesitas Java 17 y Maven.

```bash
./compilar.sh        # deja target/codice.jar
./codice             # abre Códice (compila la primera vez)
./codice --instalar  # deja el comando «codice» disponible en cualquier terminal
```

Pruebas:

```bash
mvn test
```

## Datos locales

Códice guarda tus datos solo en tu equipo, en `~/.codice/` (tiempo, notas, avance de guías y desafíos). No envía nada a ningún servidor.

## Estado

Proyecto privado, aún sin lanzar.
