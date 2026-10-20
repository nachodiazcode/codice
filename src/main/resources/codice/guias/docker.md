---
id: docker
titulo: Docker desde cero para frontend
para: Frontend y diseño
nivel: Principiante
minutos: 45
resumen: Empaqueta tu sitio (React, Vue, Svelte o Vite) en una imagen que funciona igual en cualquier computador y servidor.
variable: app = mi-app | Nombre de tu imagen: minúsculas, sin espacios (ej. portafolio)
---
## ¿Qué es Docker y por qué te sirve?
Docker mete tu proyecto en una **caja** con todo lo que necesita para funcionar: la versión de Node, las dependencias y el servidor web. Esa caja corre igual en tu Mac, en el computador de tu equipo y en la nube. Se acabó el «en mi máquina funciona».

Dos palabras que vas a ver todo el rato:

- **Imagen**: la receta congelada de la caja. Se arma una vez con `docker build`.
- **Contenedor**: una imagen funcionando. Puedes tener varios contenedores de la misma imagen.

> Para frontend, Docker sirve sobre todo para dos cosas: publicar tu sitio en cualquier servidor y que todo el equipo use exactamente la misma versión de Node.

> Los comandos de esta guía son para macOS y Linux. En Windows úsalos dentro de WSL (Ubuntu) o de Git Bash.

## Instala Docker Desktop
Descárgalo desde [docker.com](https://www.docker.com/products/docker-desktop/). En Mac elige **Apple Silicon** (M1, M2, M3, M4) o **Intel** según tu equipo: menú Apple → Acerca de este Mac.

1. Abre el instalador y arrastra Docker a Aplicaciones.
2. Abre Docker Desktop y espera a que la ballena de la barra de menú deje de moverse.
3. Vuelve aquí y aprieta **Comprobar**.

> Docker Desktop es gratis para uso personal, educación y empresas pequeñas. Si trabajas en una empresa grande, revisa sus términos de licencia.

```comando
docker --version
```

```verificar
docker info
```

## Tu primer contenedor
Este comando descarga una imagen mínima de prueba y la ejecuta. Si ves «Hello from Docker!», todo funciona.

```comando
docker run --rm hello-world
```

`--rm` borra el contenedor cuando termina, para no ir dejando cajas olvidadas.

```verificar
docker image inspect hello-world
```

## Prepara tu proyecto
Abre en Códice la carpeta de tu proyecto frontend (Archivo → Abrir carpeta). Necesitas un `package.json` con un script `build` que genere la carpeta `dist` (Vite) o `build` (Create React App).

¿No tienes un proyecto a mano? Crea uno de prueba con Vite. Te hará un par de preguntas, por eso se copia y se pega en tu Terminal:

```terminal
npm create vite@latest {{app}} -- --template react
```

> Esta guía supone que el build queda en `dist`. Si tu proyecto usa `build`, cambia `dist` por `build` en el Dockerfile.

```verificar
test -f package.json
```

## Crea el .dockerignore
Le dice a Docker qué **no** meter en la caja: así el build es más rápido y no se cuelan secretos como los archivos `.env`.

```archivo .dockerignore
node_modules
dist
build
.git
.env
.env.*
npm-debug.log*
.DS_Store
```

```verificar
test -f .dockerignore
```

## Crea el Dockerfile
El Dockerfile es la receta. Este usa **dos etapas**: la primera instala y construye con Node, y la segunda copia solo el resultado a un servidor nginx liviano. La imagen final pesa unos pocos MB y no lleva Node ni `node_modules`.

```archivo Dockerfile
# Etapa 1: construir el sitio con Node
FROM node:24-alpine AS construir
WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
RUN npm run build

# Etapa 2: servirlo con nginx
FROM nginx:stable-alpine
COPY --from=construir /app/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
```

> `npm ci` necesita el archivo `package-lock.json`. Si no lo tienes, corre `npm install` una vez para que se cree.

```verificar
test -f Dockerfile
```

## Configura nginx para tu sitio
En una SPA (React Router, Vue Router) todas las rutas tienen que llegar a `index.html`. Sin esto, recargar `/contacto` da error 404. Además, los archivos de `assets` llevan su huella en el nombre, así que se pueden guardar en caché un año.

```archivo nginx.conf
server {
    listen 80;
    root /usr/share/nginx/html;
    index index.html;

    location / {
        try_files $uri $uri/ /index.html;
    }

    location /assets/ {
        expires 1y;
        add_header Cache-Control "public, immutable";
    }
}
```

```verificar
test -f nginx.conf
```

## Construye la imagen
`-t` le pone nombre a la imagen y el punto final significa «usa esta carpeta». La primera vez tarda un poco porque descarga Node y nginx.

```comando
docker build -t {{app}} .
```

> Si falla en `npm run build`, el error es de tu proyecto y no de Docker: prueba `npm run build` fuera de Docker y arréglalo ahí.

```verificar
docker image inspect {{app}}
```

## Enciende el contenedor
`-p 8080:80` conecta el puerto 8080 de tu computador con el puerto 80 de la caja, y `-d` la deja corriendo en segundo plano.

```comando
docker run --rm -d -p 8080:80 --name {{app}} {{app}}
```

Abre `http://localhost:8080` en el navegador: ahí está tu sitio, servido desde el contenedor.

> ⚠ Si dice que el puerto está ocupado, cambia `8080:80` por `8081:80` y abre `localhost:8081`.

```verificar
curl -fsS http://localhost:8080 -o /dev/null
```

## Los comandos del día a día
Ver qué contenedores están corriendo:

```comando
docker ps
```

Ver los mensajes de tu contenedor (ideal cuando algo no carga):

```comando
docker logs {{app}}
```

Apagarlo. Como lo encendiste con `--rm`, además se borra:

```comando
docker stop {{app}}
```

Ver cuánto espacio ocupa Docker:

```comando
docker system df
```

> ⚠ `docker system prune` libera espacio borrando contenedores detenidos e imágenes sin usar. Úsalo sabiendo que esas imágenes habrá que descargarlas o construirlas de nuevo.

## Bonus: desarrollo con Docker Compose
Compose levanta tu entorno de desarrollo con un solo comando y con la misma versión de Node para todo el equipo. Tus archivos se comparten con el contenedor, así que lo que guardes en Códice se ve al instante.

```archivo compose.yaml
services:
  web:
    image: node:24-alpine
    working_dir: /app
    command: sh -c "npm install && npm run dev -- --host 0.0.0.0"
    ports:
      - "5173:5173"
    volumes:
      - ./:/app
      - /app/node_modules
```

Enciéndelo y abre `http://localhost:5173`. Para apagarlo, usa el botón Detener de la consola de Códice.

```comando
docker compose up
```

> El volumen `/app/node_modules` evita que se mezclen los módulos de tu Mac con los de Linux, que no son compatibles.

## ¡Listo! ¿Qué sigue?
Ya sabes:

- La diferencia entre imagen y contenedor.
- Escribir un Dockerfile de dos etapas para un frontend.
- Servir una SPA con nginx y caché bien configurada.
- Encender, revisar y apagar contenedores.

Lo siguiente: publica tu sitio en internet con la guía **Publica tu frontend en AWS**. Tu imagen de Docker también sirve tal cual en servicios como AWS App Runner, Google Cloud Run, Fly.io o Railway.
