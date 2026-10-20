---
id: aws-s3
titulo: Publica tu frontend en AWS (S3 + CloudFront)
para: Frontend y diseño
nivel: Intermedio
minutos: 60
resumen: Tu sitio en internet con HTTPS, rápido en todo el mundo y por muy poco dinero, sin servidores que mantener.
variable: bucket = mi-sitio-2026 | Nombre del bucket: único en todo AWS, minúsculas, números y guiones
variable: region = us-east-1 | Región de AWS (us-east-1 es Virginia; sa-east-1 es São Paulo)
variable: carpeta = dist | Carpeta que genera tu build (dist en Vite, build en Create React App)
variable: distribucion = E1234567890ABC | ID de tu distribución de CloudFront (lo verás en el paso 9)
variable: dominio = d1234abcd.cloudfront.net | Dominio que te da CloudFront (paso 9)
---
## El mapa: qué vamos a armar
Un sitio hecho con React, Vue o Vite son solo archivos: HTML, CSS, JS e imágenes. No necesita un servidor encendido; basta con guardarlos y repartirlos.

- **S3** es el disco donde quedan tus archivos. Le dicen «bucket» (balde).
- **CloudFront** es la red que los reparte desde servidores cercanos a cada visitante, con HTTPS incluido.
- El bucket queda **privado**: solo CloudFront puede leerlo. Así nadie entra por la puerta de atrás.

> Un sitio pequeño suele costar unos centavos de dólar al mes, y la capa gratuita de AWS cubre bastante al comienzo. Igual vamos a poner una alerta de gastos en el paso 2.

> Los comandos son para macOS y Linux. En Windows úsalos dentro de WSL o de Git Bash.

## Crea tu cuenta y protégela
1. Crea la cuenta en [aws.amazon.com](https://aws.amazon.com/). Pide una tarjeta, pero no cobra si no usas nada.
2. Activa **MFA** (el código del celular) en el usuario raíz: menú de tu nombre → Credenciales de seguridad.
3. Crea una **alerta de presupuesto**: busca «Budgets» → Crear presupuesto → plantilla «Presupuesto de gasto mensual» → por ejemplo 5 USD, con tu correo.

> ⚠ El usuario raíz es la llave maestra de todo. Úsalo solo para estas tareas de cuenta y nunca crees claves de acceso con él.

## Crea un usuario para publicar
Para la consola usarás un usuario con **solo** los permisos que necesitas.

1. Busca **IAM** → Usuarios → Crear usuario. Nómbralo `publicar-web`.
2. Elige «Adjuntar políticas directamente» y marca `AmazonS3FullAccess` y `CloudFrontFullAccess`.
3. Entra al usuario → Credenciales de seguridad → **Crear clave de acceso** → caso de uso «CLI».
4. Guarda la *Access key* y la *Secret key* en tu gestor de contraseñas. La secreta se muestra una sola vez.

> ⚠ Esas claves son como una contraseña: nunca las pegues en el código, en Git ni en un chat. Si se filtran, desactívalas en IAM de inmediato.

> Cuando tu equipo crezca, conviene pasar a **IAM Identity Center** (`aws configure sso`), que usa credenciales temporales en vez de claves fijas.

## Instala la AWS CLI
La CLI es el control remoto de AWS desde la terminal. En Mac, con Homebrew:

```terminal
brew install awscli
```

Sin Homebrew, o en Windows y Linux, sigue la [guía oficial de instalación](https://docs.aws.amazon.com/cli/latest/userguide/getting-started-install.html).

```verificar
aws --version
```

## Conecta la CLI con tu usuario
Este comando te pide las dos claves del paso 3, la región (`{{region}}`) y el formato (`json`). Es interactivo, así que pégalo en tu Terminal:

```terminal
aws configure
```

> Códice no ve ni guarda tus claves. Quedan en `~/.aws/credentials`, solo en tu computador.

Para confirmar quién eres para AWS (debería aparecer `publicar-web`):

```comando
aws sts get-caller-identity
```

```verificar
aws sts get-caller-identity
```

## Construye tu sitio
Abre la carpeta de tu proyecto en Códice y genera la versión final. El resultado queda en `{{carpeta}}`.

```comando
npm run build
```

```verificar
test -f {{carpeta}}/index.html
```

## Crea el bucket
El nombre tiene que ser único entre **todos** los usuarios de AWS. Si ya existe, cambia el dato «bucket» arriba y vuelve a intentar.

```comando
aws s3 mb s3://{{bucket}} --region {{region}}
```

> El bucket nace con «Bloquear todo el acceso público» activado. Déjalo así: CloudFront entrará con su propio permiso.

```verificar
aws s3api head-bucket --bucket {{bucket}}
```

## Sube tus archivos
`sync` sube solo lo que cambió, y `--delete` borra del bucket lo que ya no está en tu carpeta.

```comando
aws s3 sync {{carpeta}}/ s3://{{bucket}} --delete
```

```verificar
aws s3 ls s3://{{bucket}}/index.html
```

## Crea la distribución de CloudFront
Esto se hace en la consola web. Los nombres pueden cambiar un poco con el tiempo; busca estas opciones:

1. Busca **CloudFront** → Crear distribución.
2. **Origen**: elige tu bucket `{{bucket}}` en la lista.
3. **Acceso al origen**: «Configuración de control de acceso de origen (recomendado)» → crea uno nuevo.
4. **Protocolo del visor**: «Redirigir HTTP a HTTPS».
5. **Objeto raíz predeterminado**: `index.html`.
6. **WAF** (firewall): para empezar puedes no activarlo; tiene costo aparte.
7. Crea la distribución. Arriba aparece un aviso para **copiar la política del bucket**: cópiala, ve a S3 → `{{bucket}}` → Permisos → Política del bucket → pégala y guarda.

Anota dos datos y escríbelos arriba en «Tus datos»: el **ID** (empieza con E) y el **dominio** (termina en `.cloudfront.net`). Tarda unos minutos en quedar «Implementado».

> ⚠ Si te saltas la política del bucket, CloudFront no puede leer tus archivos y verás «Access Denied».

## Arregla las rutas de tu SPA
Como el bucket es privado, cuando alguien abre `/contacto` S3 responde 403: ese archivo no existe, porque la ruta la maneja tu router. Hay que mandar esas respuestas a `index.html`:

1. CloudFront → tu distribución → pestaña **Páginas de error** → Crear respuesta de error personalizada.
2. Código de error **403** → Personalizar respuesta: sí → ruta `/index.html` → código de respuesta **200**.
3. Repite lo mismo con el **404**.

> Si tu sitio no tiene rutas (una sola página, o HTML puro), puedes saltarte este paso.

## ¡Míralo en internet!
Abre `https://{{dominio}}` en el navegador. Ese es tu sitio, con HTTPS, servido por CloudFront.

```comando
curl -sI https://{{dominio}}
```

```verificar
curl -fsSI https://{{dominio}}
```

## Publica cambios con un solo comando
Cada vez que cambies tu sitio: construyes, subes y le pides a CloudFront que olvide su copia vieja («invalidar»). Guarda este comando en Ejecutar → Agregar mi comando… para tenerlo a un clic.

```comando
npm run build && aws s3 sync {{carpeta}}/ s3://{{bucket}} --delete && aws cloudfront create-invalidation --distribution-id {{distribucion}} --paths "/*"
```

> Las primeras 1.000 rutas invalidadas al mes son gratis, y `"/*"` cuenta como una sola.

## Opcional: tu propio dominio
1. Pide un certificado en **ACM**, sí o sí en la región **us-east-1** (es la que usa CloudFront), con validación por DNS.
2. Agrega en tu DNS el registro CNAME que te muestra ACM y espera a que diga «Emitido».
3. En la distribución → Editar → **Nombres de dominio alternativos**: `www.tudominio.com` → elige el certificado.
4. En tu DNS, apunta `www` a `{{dominio}}`: un CNAME, o un registro *alias* si usas Route 53.

## Cómo apagar todo (para no pagar)
Si era una prueba, bórralo en este orden:

1. CloudFront → tu distribución → **Deshabilitar**. Espera a que termine y luego **Eliminar**.
2. Borra el bucket con todo su contenido:

```terminal
aws s3 rb s3://{{bucket}} --force
```

> ⚠ `--force` borra todos los archivos del bucket sin preguntar. Revisa bien el nombre antes de apretar Enter: por eso este comando solo se copia.

## ¡Publicaste en AWS! ¿Qué sigue?
Ahora sabes:

- Separar el almacenamiento (S3) de la entrega (CloudFront).
- Dejar un bucket privado y abrirlo solo a CloudFront.
- Hacer que las rutas de una SPA funcionen.
- Publicar cambios con un solo comando.

Otros caminos que vale la pena conocer:

- **AWS Amplify Hosting**: conectas tu repo de GitHub y publica solo en cada push.
- **Netlify, Vercel o GitHub Pages**: lo más simple para sitios personales.
- **App Runner**: si tu app necesita servidor, sube la imagen de la guía de Docker y AWS la ejecuta.
