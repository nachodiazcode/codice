package codice.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Los lenguajes con los que se puede empezar un proyecto, como en el «Nuevo proyecto» de IntelliJ: cada uno
 * con su ícono (una sigla con sus colores), un lema, un primer programa listo para correr y lo que hace falta
 * instalar. Los frameworks reutilizan las plantillas de {@link Oficio}.
 */
public final class Inicios {
    private Inicios() {
    }

    public static final List<String> CATEGORIAS = List.of("Populares", "Web", "Móvil", "Servidor", "Sistemas",
            "Datos y ciencia", "Funcionales", "Clásicos", "Scripts");

    /**
     * Un punto de partida. {@code oficio} no es null cuando la plantilla sale de {@link Oficio};
     * {@code archivo} es el nombre del archivo principal.
     */
    public record Inicio(String id, String nombre, String categoria, String sigla, int color, int color2, String lema,
                         Lenguaje lenguaje, String archivo, String plantilla, String ejecutar, String necesitas,
                         Oficio oficio, boolean popular) {

        /** El contenido del archivo principal. */
        public String contenido() {
            return oficio != null ? oficio.plantilla() : plantilla;
        }

        /** El nombre del archivo principal. */
        public String nombreArchivo() {
            return oficio != null ? oficio.alias + oficio.lenguaje.extension : archivo;
        }

        public boolean coincide(String busqueda) {
            if (busqueda == null || busqueda.isBlank()) {
                return true;
            }
            String b = sinTildes(busqueda.strip().toLowerCase(Locale.ROOT));
            return sinTildes((nombre + " " + categoria + " " + lema + " " + sigla).toLowerCase(Locale.ROOT)).contains(b);
        }
    }

    private static String sinTildes(String t) {
        return java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    private static final List<Inicio> TODOS = new ArrayList<>();

    private static void desde(Oficio o, String categoria, String sigla, int c1, int c2, String lema, String ejecutar,
                              String necesitas, boolean popular) {
        TODOS.add(new Inicio(o.id, o.nombre.replace(" de escritorio", ""), categoria, sigla, c1, c2, lema, o.lenguaje,
                null, null, ejecutar, necesitas, o, popular));
    }

    private static void nuevo(String id, String nombre, String categoria, String sigla, int c1, int c2, String lema,
                              Lenguaje lenguaje, String archivo, String ejecutar, String necesitas, boolean popular,
                              String plantilla) {
        TODOS.add(new Inicio(id, nombre, categoria, sigla, c1, c2, lema, lenguaje, archivo, plantilla.stripIndent(),
                ejecutar, necesitas, null, popular));
    }

    static {
        // ---------------------------------------------------------------- web y lo más usado
        desde(Oficio.PYTHON, "Datos y ciencia", "Py", 0x3776AB, 0xFFD43B, "Datos, IA y scripts en minutos",
                "python3 principal.py", "Python 3 (python.org)", true);
        desde(Oficio.JAVA, "Servidor", "J", 0xE76F00, 0x5382A1, "El clásico que mueve bancos y Android",
                "java Principal.java", "Java 17 o más nuevo", true);
        desde(Oficio.JAVASCRIPT, "Web", "JS", 0xF7DF1E, 0xE0B000, "El lenguaje de la web",
                "node principal.js", "Node.js (nodejs.org)", true);
        desde(Oficio.TYPESCRIPT, "Web", "TS", 0x3178C6, 0x235A97, "JavaScript con tipos que te cuidan",
                "npx tsx principal.ts", "Node.js", true);
        desde(Oficio.PHP, "Web", "php", 0x777BB4, 0x4F5B93, "Medio internet corre aquí",
                "php -S localhost:8000", "PHP 8", true);
        desde(Oficio.REACT, "Web", "⚛", 0x61DAFB, 0x20232A, "Interfaces con componentes", "npm create vite@latest",
                "Node.js", false);
        desde(Oficio.VUE, "Web", "V", 0x42B883, 0x35495E, "Progresivo y amable", "npm create vue@latest", "Node.js",
                false);
        desde(Oficio.ANGULAR, "Web", "A", 0xDD0031, 0xC3002F, "Aplicaciones grandes y ordenadas", "npx @angular/cli new",
                "Node.js", false);
        desde(Oficio.SVELTE, "Web", "S", 0xFF3E00, 0xC43100, "Menos código, más magia", "npx sv create", "Node.js",
                false);
        desde(Oficio.TAILWIND, "Web", "tw", 0x38BDF8, 0x0E7490, "Diseña sin salir del HTML",
                "Abre pagina.html en el navegador", "Un navegador", false);
        desde(Oficio.SASS, "Web", "Ss", 0xCC6699, 0xA0496F, "CSS con superpoderes", "npx sass estilos.scss estilos.css",
                "Node.js", false);
        desde(Oficio.WORDPRESS, "Web", "W", 0x21759B, 0x464342, "El CMS más usado del mundo",
                "Cópialo en wp-content/plugins", "WordPress", false);

        // ---------------------------------------------------------------- móvil
        nuevo("kotlin", "Kotlin", "Móvil", "Kt", 0x7F52FF, 0xE44857, "Android moderno y Java con superpoderes",
                Lenguaje.KOTLIN, "Principal.kt",
                "kotlinc Principal.kt -include-runtime -d principal.jar && java -jar principal.jar",
                "Kotlin (brew install kotlin)", true, """
                // Tu primer programa en Kotlin, creado con Códice.
                fun main() {
                    val lenguajes = listOf("Kotlin", "Java", "Python")
                    println("¡Hola desde Códice! ✦")
                    lenguajes.forEachIndexed { i, nombre -> println("${i + 1}. $nombre") }
                }
                """);
        nuevo("swift", "Swift", "Móvil", "Sw", 0xF05138, 0xFF8A3D, "Apps para iPhone, iPad y Mac",
                Lenguaje.SWIFT, "main.swift", "swift main.swift", "Xcode o las Command Line Tools", true, """
                // Tu primer programa en Swift, creado con Códice.
                let lenguajes = ["Swift", "Kotlin", "Dart"]
                print("¡Hola desde Códice! ✦")
                for (i, nombre) in lenguajes.enumerated() {
                    print("\\(i + 1). \\(nombre)")
                }
                """);
        nuevo("dart", "Dart", "Móvil", "Dt", 0x0175C2, 0x13B9FD, "Flutter: una app, todas las pantallas",
                Lenguaje.DART, "main.dart", "dart run main.dart", "Dart o Flutter (flutter.dev)", false, """
                // Tu primer programa en Dart, creado con Códice.
                void main() {
                  final lenguajes = ['Dart', 'Kotlin', 'Swift'];
                  print('¡Hola desde Códice! ✦');
                  for (var i = 0; i < lenguajes.length; i++) {
                    print('${i + 1}. ${lenguajes[i]}');
                  }
                }
                """);

        // ---------------------------------------------------------------- servidor
        nuevo("go", "Go", "Servidor", "Go", 0x00ADD8, 0x5DC9E2, "Servidores simples y muy rápidos",
                Lenguaje.GO, "main.go", "go run main.go", "Go (go.dev)", true, """
                // Tu primer programa en Go, creado con Códice.
                package main

                import "fmt"

                func main() {
                	lenguajes := []string{"Go", "Rust", "C"}
                	fmt.Println("¡Hola desde Códice! ✦")
                	for i, nombre := range lenguajes {
                		fmt.Printf("%d. %s\\n", i+1, nombre)
                	}
                }
                """);
        nuevo("csharp", "C#", "Servidor", "C#", 0x68217A, 0x9B4F96, ".NET, Unity y videojuegos",
                Lenguaje.CSHARP, "Program.cs", "dotnet new console && dotnet run", ".NET (dotnet.microsoft.com)", true, """
                // Tu primer programa en C#, creado con Códice.
                var lenguajes = new[] { "C#", "F#", "Visual Basic" };
                Console.WriteLine("¡Hola desde Códice! ✦");
                for (var i = 0; i < lenguajes.Length; i++)
                {
                    Console.WriteLine($"{i + 1}. {lenguajes[i]}");
                }
                """);
        nuevo("ruby", "Ruby", "Servidor", "Rb", 0xCC342D, 0x8B1E1E, "Pensado para la felicidad de quien programa",
                Lenguaje.RUBY, "principal.rb", "ruby principal.rb", "Ruby (ruby-lang.org)", false, """
                # Tu primer programa en Ruby, creado con Códice.
                lenguajes = %w[Ruby Elixir Crystal]
                puts "¡Hola desde Códice! ✦"
                lenguajes.each_with_index { |nombre, i| puts "#{i + 1}. #{nombre}" }
                """);
        nuevo("scala", "Scala", "Servidor", "Sc", 0xDC322F, 0x8B1C1A, "Funcional y orientado a objetos a la vez",
                Lenguaje.SCALA, "Principal.scala", "scala run Principal.scala", "Scala 3 (scala-lang.org)", false, """
                // Tu primer programa en Scala 3, creado con Códice.
                @main def principal(): Unit =
                  val lenguajes = List("Scala", "Kotlin", "Java")
                  println("¡Hola desde Códice! ✦")
                  for (nombre, i) <- lenguajes.zipWithIndex do println(s"${i + 1}. $nombre")
                """);
        nuevo("groovy", "Groovy", "Servidor", "Gr", 0x4298B8, 0x2E6E86, "Scripts y Gradle con sabor a Java",
                Lenguaje.GROOVY, "principal.groovy", "groovy principal.groovy", "Groovy (groovy-lang.org)", false, """
                // Tu primer programa en Groovy, creado con Códice.
                def lenguajes = ['Groovy', 'Java', 'Kotlin']
                println '¡Hola desde Códice! ✦'
                lenguajes.eachWithIndex { nombre, i -> println "${i + 1}. ${nombre}" }
                """);

        // ---------------------------------------------------------------- sistemas
        nuevo("c", "C", "Sistemas", "C", 0x5C6BC0, 0x283593, "La base de casi todo",
                Lenguaje.C, "principal.c", "cc principal.c -o principal && ./principal", "Un compilador de C (clang o gcc)",
                true, """
                /* Tu primer programa en C, creado con Códice. */
                #include <stdio.h>

                int main(void) {
                    const char *lenguajes[] = {"C", "C++", "Rust"};
                    printf("¡Hola desde Códice! ✦\\n");
                    for (int i = 0; i < 3; i++) {
                        printf("%d. %s\\n", i + 1, lenguajes[i]);
                    }
                    return 0;
                }
                """);
        nuevo("cpp", "C++", "Sistemas", "C++", 0x00599C, 0x004482, "Juegos, motores y alto rendimiento",
                Lenguaje.CPP, "principal.cpp", "c++ -std=c++17 principal.cpp -o principal && ./principal",
                "Un compilador de C++ (clang++ o g++)", true, """
                // Tu primer programa en C++, creado con Códice.
                #include <iostream>
                #include <string>
                #include <vector>

                int main() {
                    std::vector<std::string> lenguajes{"C++", "C", "Rust"};
                    std::cout << "¡Hola desde Códice! ✦\\n";
                    for (std::size_t i = 0; i < lenguajes.size(); ++i) {
                        std::cout << i + 1 << ". " << lenguajes[i] << '\\n';
                    }
                }
                """);
        nuevo("rust", "Rust", "Sistemas", "Rs", 0xDEA584, 0xB7410E, "Rápido y sin miedo a la memoria",
                Lenguaje.RUST, "main.rs", "rustc main.rs && ./main", "Rust (rustup.rs)", true, """
                // Tu primer programa en Rust, creado con Códice.
                fn main() {
                    let lenguajes = ["Rust", "Go", "C"];
                    println!("¡Hola desde Códice! ✦");
                    for (i, nombre) in lenguajes.iter().enumerate() {
                        println!("{}. {}", i + 1, nombre);
                    }
                }
                """);

        // ---------------------------------------------------------------- datos y ciencia
        nuevo("sql", "SQL", "Datos y ciencia", "SQL", 0x336791, 0x1F4A6E, "Pregúntale a tus datos",
                Lenguaje.SQL, "consultas.sql", "sqlite3 :memory: < consultas.sql", "SQLite (viene en macOS)", true, """
                -- Tu primera base de datos, creada con Códice.
                CREATE TABLE lenguajes (
                  id INTEGER PRIMARY KEY,
                  nombre TEXT NOT NULL,
                  anio INTEGER
                );

                INSERT INTO lenguajes (nombre, anio) VALUES
                  ('SQL', 1974), ('Python', 1991), ('Java', 1995);

                SELECT nombre, anio FROM lenguajes ORDER BY anio;
                """);
        nuevo("r", "R", "Datos y ciencia", "R", 0x276DC3, 0x165CAA, "Estadística y gráficos de primera",
                Lenguaje.R, "analisis.R", "Rscript analisis.R", "R (r-project.org)", false, """
                # Tu primer programa en R, creado con Códice.
                lenguajes <- c("R", "Python", "Julia")
                cat("¡Hola desde Códice! ✦\\n")
                for (i in seq_along(lenguajes)) {
                  cat(i, ". ", lenguajes[i], "\\n", sep = "")
                }
                """);
        nuevo("julia", "Julia", "Datos y ciencia", "jl", 0x9558B2, 0x389826, "Cálculo científico veloz",
                Lenguaje.JULIA, "principal.jl", "julia principal.jl", "Julia (julialang.org)", false, """
                # Tu primer programa en Julia, creado con Códice.
                lenguajes = ["Julia", "Python", "R"]
                println("¡Hola desde Códice! ✦")
                for (i, nombre) in enumerate(lenguajes)
                    println("$i. $nombre")
                end
                """);

        // ---------------------------------------------------------------- funcionales
        nuevo("haskell", "Haskell", "Funcionales", "λ", 0x5E5086, 0x8F4E8B, "Funciones puras, ideas claras",
                Lenguaje.HASKELL, "Main.hs", "runghc Main.hs", "GHC (haskell.org/ghcup)", false, """
                -- Tu primer programa en Haskell, creado con Códice.
                main :: IO ()
                main = do
                  putStrLn "¡Hola desde Códice! ✦"
                  mapM_ (\\(i, nombre) -> putStrLn (show i ++ ". " ++ nombre)) (zip [1 :: Int ..] lenguajes)
                  where
                    lenguajes = ["Haskell", "Elm", "OCaml"]
                """);
        nuevo("elixir", "Elixir", "Funcionales", "Ex", 0x6E4A7E, 0x4B275F, "Sistemas que no se caen",
                Lenguaje.ELIXIR, "principal.exs", "elixir principal.exs", "Elixir (elixir-lang.org)", false, """
                # Tu primer programa en Elixir, creado con Códice.
                lenguajes = ["Elixir", "Erlang", "Gleam"]
                IO.puts("¡Hola desde Códice! ✦")

                lenguajes
                |> Enum.with_index(1)
                |> Enum.each(fn {nombre, i} -> IO.puts("#{i}. #{nombre}") end)
                """);
        nuevo("clojure", "Clojure", "Funcionales", "Clj", 0x5881D8, 0x63B132, "Lisp moderno sobre la JVM",
                Lenguaje.CLOJURE, "principal.clj", "clojure -M principal.clj", "Clojure (clojure.org)", false, """
                ;; Tu primer programa en Clojure, creado con Códice.
                (def lenguajes ["Clojure" "Lisp" "Scheme"])
                (println "¡Hola desde Códice! ✦")
                (doseq [[i nombre] (map-indexed vector lenguajes)]
                  (println (str (inc i) ". " nombre)))
                """);
        nuevo("lisp", "Lisp", "Funcionales", "( )", 0x3F4F7F, 0x6C7A9C, "El abuelo elegante de la IA",
                Lenguaje.LISP, "principal.lisp", "sbcl --script principal.lisp", "SBCL (sbcl.org)", false, """
                ;; Tu primer programa en Common Lisp, creado con Códice.
                (defparameter *lenguajes* '("Lisp" "Clojure" "Scheme"))
                (format t "¡Hola desde Códice! ✦~%")
                (loop for nombre in *lenguajes*
                      for i from 1
                      do (format t "~a. ~a~%" i nombre))
                """);

        // ---------------------------------------------------------------- clásicos
        nuevo("pascal", "Pascal", "Clásicos", "Pas", 0x2D6DB5, 0x1B4A80, "Donde muchos aprendimos a programar",
                Lenguaje.PASCAL, "principal.pas", "fpc principal.pas && ./principal", "Free Pascal (freepascal.org)",
                true, """
                { Tu primer programa en Pascal, creado con Códice. }
                program Principal;

                const
                  Lenguajes: array[1..3] of string = ('Pascal', 'Delphi', 'Modula-2');

                var
                  I: Integer;

                begin
                  WriteLn('¡Hola desde Códice!');
                  for I := 1 to 3 do
                    WriteLn(I, '. ', Lenguajes[I]);
                end.
                """);
        nuevo("cobol", "COBOL", "Clásicos", "CBL", 0x005CA5, 0x003B6F, "Todavía mueve la banca del mundo",
                Lenguaje.COBOL, "principal.cob", "cobc -x -free principal.cob && ./principal", "GnuCOBOL",
                true, """
                *> Tu primer programa en COBOL, creado con Códice.
                IDENTIFICATION DIVISION.
                PROGRAM-ID. PRINCIPAL.
                DATA DIVISION.
                WORKING-STORAGE SECTION.
                01 CONTADOR PIC 9 VALUE 1.
                PROCEDURE DIVISION.
                    DISPLAY "Hola desde Codice!".
                    PERFORM UNTIL CONTADOR > 3
                        DISPLAY "Linea " CONTADOR
                        ADD 1 TO CONTADOR
                    END-PERFORM.
                    STOP RUN.
                """);
        nuevo("fortran", "Fortran", "Clásicos", "F", 0x734F96, 0x4D2A6F, "Cálculo científico desde 1957",
                Lenguaje.FORTRAN, "principal.f90", "gfortran principal.f90 -o principal && ./principal",
                "gfortran (viene con GCC)", false, """
                ! Tu primer programa en Fortran, creado con Códice.
                program principal
                  implicit none
                  character(len=10), dimension(3) :: lenguajes = [character(len=10) :: 'Fortran', 'C', 'Julia']
                  integer :: i
                  print '(a)', 'Hola desde Codice!'
                  do i = 1, size(lenguajes)
                    print '(i0, a, a)', i, '. ', trim(lenguajes(i))
                  end do
                end program principal
                """);
        nuevo("ensamblador", "Ensamblador", "Clásicos", "ASM", 0x6E6E6E, 0x3A3A3A, "Hablarle directo al procesador",
                Lenguaje.ENSAMBLADOR, "hola.asm", "nasm -f elf64 hola.asm && ld hola.o -o hola && ./hola",
                "NASM en Linux x86-64", false, """
                ; Hola mundo en ensamblador x86-64 (Linux, NASM), creado con Códice.
                section .data
                    mensaje db "Hola desde Codice!", 10
                    largo   equ $ - mensaje

                section .text
                    global _start

                _start:
                    mov rax, 1          ; write
                    mov rdi, 1          ; a la pantalla
                    mov rsi, mensaje
                    mov rdx, largo
                    syscall
                    mov rax, 60         ; exit
                    xor rdi, rdi
                    syscall
                """);
        nuevo("visualbasic", "Visual Basic", "Clásicos", "VB", 0x945DB7, 0x68217A, "Simple, legible y aún vigente",
                Lenguaje.VISUAL_BASIC, "Programa.vb", "dotnet new console -lang VB && dotnet run",
                ".NET (dotnet.microsoft.com)", false, """
                ' Tu primer programa en Visual Basic, creado con Códice.
                Module Programa
                    Sub Main()
                        Dim lenguajes = {"Visual Basic", "C#", "F#"}
                        Console.WriteLine("¡Hola desde Códice! ✦")
                        For i = 0 To lenguajes.Length - 1
                            Console.WriteLine($"{i + 1}. {lenguajes(i)}")
                        Next
                    End Sub
                End Module
                """);

        // ---------------------------------------------------------------- scripts
        nuevo("bash", "Bash", "Scripts", "$_", 0x4EAA25, 0x2E6B15, "Automatiza tu día en la terminal",
                Lenguaje.SHELL, "principal.sh", "bash principal.sh", "Viene en macOS y Linux", false, """
                #!/usr/bin/env bash
                # Tu primer script en Bash, creado con Códice.
                lenguajes=("Bash" "Zsh" "Fish")
                echo "¡Hola desde Códice! ✦"
                for i in "${!lenguajes[@]}"; do
                  echo "$((i + 1)). ${lenguajes[$i]}"
                done
                """);
        nuevo("powershell", "PowerShell", "Scripts", "PS", 0x5391FE, 0x2C5591, "Automatiza Windows (y más)",
                Lenguaje.POWERSHELL, "principal.ps1", "pwsh -File principal.ps1", "PowerShell 7", false, """
                # Tu primer script en PowerShell, creado con Códice.
                $lenguajes = @('PowerShell', 'Bash', 'Python')
                Write-Output '¡Hola desde Códice! ✦'
                for ($i = 0; $i -lt $lenguajes.Count; $i++) {
                    Write-Output "$($i + 1). $($lenguajes[$i])"
                }
                """);
        nuevo("lua", "Lua", "Scripts", "Lua", 0x000080, 0x4A4AB0, "Pequeño, rápido y dentro de mil juegos",
                Lenguaje.LUA, "principal.lua", "lua principal.lua", "Lua (lua.org)", false, """
                -- Tu primer programa en Lua, creado con Códice.
                local lenguajes = { "Lua", "Python", "Ruby" }
                print("¡Hola desde Códice! ✦")
                for i, nombre in ipairs(lenguajes) do
                  print(i .. ". " .. nombre)
                end
                """);
        nuevo("perl", "Perl", "Scripts", "Pl", 0x39457E, 0x1F2A55, "El cuchillo suizo del texto",
                Lenguaje.PERL, "principal.pl", "perl principal.pl", "Viene en macOS y Linux", false, """
                # Tu primer programa en Perl, creado con Códice.
                use strict;
                use warnings;
                use utf8;
                binmode STDOUT, ':encoding(UTF-8)';

                my @lenguajes = ('Perl', 'Ruby', 'Python');
                print "¡Hola desde Códice! ✦\\n";
                for my $i (0 .. $#lenguajes) {
                    printf "%d. %s\\n", $i + 1, $lenguajes[$i];
                }
                """);
    }

    public static List<Inicio> todos() {
        return List.copyOf(TODOS);
    }

    /** Los de una categoría («Populares» junta los más usados) que coinciden con la búsqueda. */
    public static List<Inicio> filtrar(String categoria, String busqueda) {
        List<Inicio> salida = new ArrayList<>();
        for (Inicio i : TODOS) {
            boolean enCategoria = categoria == null || categoria.equals("Todos")
                    || ("Populares".equals(categoria) ? i.popular() : i.categoria().equals(categoria));
            if (enCategoria && i.coincide(busqueda)) {
                salida.add(i);
            }
        }
        return salida;
    }

    public static Inicio porId(String id) {
        for (Inicio i : TODOS) {
            if (i.id().equals(id)) {
                return i;
            }
        }
        return null;
    }
}
