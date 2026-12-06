/*
 * AgroPesa - Modelo C4 (Structurizr DSL)
 *
 * Ver:  docker run -it --rm -p 8081:8080 -v "$PWD/docs/c4:/usr/local/structurizr" structurizr/lite
 *       y abre http://localhost:8081
 */
workspace "AgroPesa" "Sistema de compras, ventas y merma para un negocio de acopio de maracuyá." {

    !identifiers hierarchical

    model {
        properties {
            "structurizr.groupSeparator" "/"
        }

        administrador = person "Administrador" "Dueño o encargado del acopio. Registra compras, ventas, precios y revisa reportes." "Usuario"
        agricultor = person "Agricultor (proveedor)" "Vende su fruta al acopio. Recibe la liquidación de su compra en PDF o impresa." "Externo"
        comprador = person "Comprador" "Compra la fruta de Primera." "Externo"
        fabrica = person "Fábrica" "Compra la pasa los sábados y la vuelve a pesar." "Externo"

        google = softwareSystem "Google Identity" "Inicio de sesión con cuenta de Google (OAuth 2.0 / OpenID Connect, ID token + JWKS)." "Externo"
        ghcr = softwareSystem "GitHub Actions y GHCR" "Integración continua y registro de imágenes Docker." "Externo"

        agropesa = softwareSystem "AgroPesa" "Registra compras pesa por pesa, ventas, venta de pasa a fábrica con merma, precios y reportes." {

            spa = container "Aplicación web" "Interfaz del administrador: inicio, compras, ventas, fábrica, precios y reportes." "Angular, TypeScript, Nginx" "Navegador"

            api = container "API AgroPesa" "API REST. Monolito modular con un módulo por contexto delimitado." "Java 25, Spring Boot 4" {
                group "Núcleo" {
                    security = component "Seguridad" "Valida el JWT, extrae companyId (tenant), CORS y errores RFC 9457." "Spring Security, OAuth2 Resource Server"
                }
                group "Contextos" {
                    accounts = component "Cuentas" "Empresa (RUC, logo), cuenta del administrador, login con correo y con Google." "Módulo"
                    partners = component "Socios" "Proveedores, compradores y fábricas. Dar de baja y reactivar." "Módulo"
                    catalog = component "Catálogo y precios" "Productos, calidades y precios de compra con historial." "Módulo"
                    purchases = component "Compras" "Compra con líneas por calidad y pesajes (caja o jaba). Lotes de pasa." "Módulo"
                    sales = component "Ventas y fábrica" "Ventas a compradores y a fábrica, liquidación de lotes y merma." "Módulo"
                    inventory = component "Inventario" "Stock por calidad y merma manual." "Módulo"
                    reports = component "Reportes" "Inicio (dashboard) y reportes en JSON, PDF y Excel." "Módulo, OpenPDF, Apache POI"
                }
                group "Anticorrupción" {
                    googleAcl = component "GoogleIdentityAcl" "Verifica el ID token de Google y lo traduce a ExternalIdentity." "Adaptador ACL"
                }
            }

            db = container "Base de datos" "Empresas, cuentas, socios, catálogo, compras, ventas y merma. Tablas creadas por Hibernate." "PostgreSQL 17" "Base de datos"
        }

        # Personas
        administrador -> agropesa.spa "Usa" "HTTPS"
        agropesa.spa -> agropesa.api "Llama a" "JSON/HTTPS, Bearer JWT"
        agropesa.spa -> google "Obtiene el ID token" "Google Identity Services"
        administrador -> agricultor "Entrega la liquidación (PDF o impresa)"
        agricultor -> administrador "Vende fruta"
        administrador -> comprador "Vende Primera"
        administrador -> fabrica "Vende pasa"

        # Dentro de la API
        agropesa.spa -> agropesa.api.security "Envía el token"
        agropesa.api.security -> agropesa.api.accounts "Identifica la empresa"
        agropesa.api.accounts -> agropesa.api.googleAcl "Verifica identidad externa" "Puerto ExternalIdentityVerifier"
        agropesa.api.googleAcl -> google "Descarga las claves públicas (JWKS)" "HTTPS"
        agropesa.api.accounts -> agropesa.api.catalog "Publica CompanyRegistered" "Evento de dominio"
        agropesa.api.purchases -> agropesa.api.partners "Consulta proveedores" "ACL / Open Host Service"
        agropesa.api.purchases -> agropesa.api.catalog "Consulta calidades y precio vigente" "ACL / Open Host Service"
        agropesa.api.purchases -> agropesa.api.sales "Pregunta qué lotes ya se vendieron" "Puerto SettledLots"
        agropesa.api.sales -> agropesa.api.partners "Consulta compradores y fábricas" "ACL"
        agropesa.api.sales -> agropesa.api.purchases "Obtiene los lotes de pasa" "ACL"
        agropesa.api.sales -> agropesa.api.inventory "Verifica stock disponible" "Puerto Stock"
        agropesa.api.inventory -> agropesa.api.purchases "Kilos comprados por calidad" "ACL"
        agropesa.api.inventory -> agropesa.api.sales "Kilos vendidos y lotes liquidados" "ACL"
        agropesa.api.reports -> agropesa.api.purchases "Lee compras"
        agropesa.api.reports -> agropesa.api.sales "Lee ventas y merma"
        agropesa.api.reports -> agropesa.api.inventory "Lee stock"
        agropesa.api.reports -> agropesa.api.catalog "Lee precios"
        agropesa.api.reports -> agropesa.api.accounts "Obtiene el membrete y el logo"

        agropesa.api.accounts -> agropesa.db "Lee y escribe" "JPA/JDBC"
        agropesa.api.partners -> agropesa.db "Lee y escribe" "JPA/JDBC"
        agropesa.api.catalog -> agropesa.db "Lee y escribe" "JPA/JDBC"
        agropesa.api.purchases -> agropesa.db "Lee y escribe" "JPA/JDBC"
        agropesa.api.sales -> agropesa.db "Lee y escribe" "JPA/JDBC"
        agropesa.api.inventory -> agropesa.db "Lee y escribe" "JPA/JDBC"

        ghcr -> agropesa.api "Construye, prueba y publica la imagen"

        produccion = deploymentEnvironment "Producción" {
            deploymentNode "VPS" "Servidor Linux pequeño (2 GB RAM)" "Ubuntu, Docker Engine" {
                deploymentNode "Proxy" "" "Caddy o Nginx con HTTPS (Let's Encrypt)" {
                    spaInstancia = containerInstance agropesa.spa
                }
                deploymentNode "Contenedor backend" "" "Docker, eclipse-temurin:25-jre" {
                    apiInstancia = containerInstance agropesa.api
                }
                deploymentNode "Contenedor db" "" "Docker, postgres:17-alpine, volumen datos-postgres" {
                    dbInstancia = containerInstance agropesa.db
                }
            }
        }
    }

    views {
        systemContext agropesa "Contexto" "Quién usa AgroPesa y con qué sistemas externos se relaciona." {
            include *
            include agricultor comprador fabrica
            autoLayout lr
        }

        container agropesa "Contenedores" "Aplicación web, API y base de datos." {
            include *
            autoLayout lr
        }

        component agropesa.api "Componentes" "Módulos del monolito modular y cómo se integran." {
            include *
            autoLayout tb
        }

        deployment agropesa produccion "Despliegue" "Despliegue recomendado con docker compose en un VPS." {
            include *
            autoLayout lr
        }

        styles {
            element "Element" {
                fontSize 22
            }
            element "Person" {
                shape Person
                background #4B1D52
                color #ffffff
            }
            element "Externo" {
                background #8A7F8D
                color #ffffff
            }
            element "Software System" {
                background #4B1D52
                color #ffffff
            }
            element "Container" {
                background #6E3A78
                color #ffffff
            }
            element "Component" {
                background #F6C324
                color #2B1030
            }
            element "Navegador" {
                shape WebBrowser
            }
            element "Base de datos" {
                shape Cylinder
                background #3F7D20
            }
            relationship "Relationship" {
                color #4B1D52
            }
        }
    }

}
