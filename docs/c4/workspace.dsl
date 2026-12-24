/*
 * AgroPesa - C4 model (Structurizr DSL)
 *
 * View:  docker run -it --rm -p 8081:8080 -v "$PWD/docs/c4:/usr/local/structurizr" structurizr/lite
 *        and open http://localhost:8081
 */
workspace "AgroPesa" "Purchases, sales and shrinkage system for a passion fruit buying business." {

    !identifiers hierarchical

    model {
        properties {
            "structurizr.groupSeparator" "/"
        }

        administrator = person "Administrator" "Owner or manager of the business. Records purchases, sales and prices, and reviews reports." "User"
        farmer = person "Farmer (supplier)" "Sells fruit to the business. Receives the purchase settlement as a PDF or on paper." "External"
        buyer = person "Buyer" "Buys first-grade fruit." "External"
        factory = person "Factory" "Buys factory-grade fruit on Saturdays and weighs it again." "External"

        google = softwareSystem "Google Identity" "Sign-in with a Google account (OAuth 2.0 / OpenID Connect, ID token + JWKS)." "External"
        ghcr = softwareSystem "GitHub Actions and GHCR" "Continuous integration and Docker image registry." "External"

        agropesa = softwareSystem "AgroPesa" "Records purchases weighing by weighing, sales, factory sales with shrinkage, prices and reports." {

            spa = container "Web application" "Administrator interface: dashboard, purchases, sales, factory, prices and reports." "Angular, TypeScript" "Browser"

            api = container "AgroPesa API" "REST API. Modular monolith with one module per bounded context." "Java 25, Spring Boot 4" {
                group "Core" {
                    security = component "Security" "Validates the JWT, checks that the user and the company are active, extracts companyId (tenant), and handles CORS and RFC 9457 errors." "Spring Security, OAuth2 Resource Server"
                }
                group "Contexts" {
                    accounts = component "Accounts" "Companies (RUC, logo, status), users, email and Google sign-in, platform administration." "Module"
                    partners = component "Partners" "Suppliers, buyers and factories. Deactivation and reactivation." "Module"
                    catalog = component "Catalog and prices" "Products, grades and purchase prices with history." "Module"
                    purchases = component "Purchases" "Purchases with lines per grade and weighings (box or crate). Factory fruit lots." "Module"
                    sales = component "Sales and factory" "Sales to buyers and factories, lot settlement, shrinkage and carry-over." "Module"
                    inventory = component "Inventory" "Stock per grade and manual shrinkage." "Module"
                    reports = component "Reports" "Dashboard and reports as JSON, PDF and Excel." "Module, OpenPDF, Apache POI"
                }
                group "Anti-corruption" {
                    googleAcl = component "GoogleIdentityAcl" "Verifies the Google ID token and translates it into ExternalIdentity." "ACL adapter"
                }
            }

            db = container "Database" "Companies, accounts, partners, catalog, purchases, sales and shrinkage. Tables created by Hibernate." "PostgreSQL 17" "Database"
        }

        # People
        administrator -> agropesa.spa "Uses" "HTTPS"
        agropesa.spa -> agropesa.api "Calls" "JSON/HTTPS, Bearer JWT"
        agropesa.spa -> google "Obtains the ID token" "Google Identity Services"
        administrator -> farmer "Delivers the settlement (PDF or paper)"
        farmer -> administrator "Sells fruit"
        administrator -> buyer "Sells first-grade fruit"
        administrator -> factory "Sells factory-grade fruit"

        # Inside the API
        agropesa.spa -> agropesa.api.security "Sends the token"
        agropesa.api.security -> agropesa.api.accounts "Identifies the company"
        agropesa.api.accounts -> agropesa.api.googleAcl "Verifies the external identity" "ExternalIdentityVerifier port"
        agropesa.api.googleAcl -> google "Downloads the public keys (JWKS)" "HTTPS"
        agropesa.api.accounts -> agropesa.api.catalog "Publishes CompanyRegistered" "Domain event"
        agropesa.api.purchases -> agropesa.api.partners "Queries suppliers" "ACL / Open Host Service"
        agropesa.api.purchases -> agropesa.api.catalog "Queries grades and the price in force" "ACL / Open Host Service"
        agropesa.api.purchases -> agropesa.api.sales "Asks which lots have already been sold" "SettledLots port"
        agropesa.api.sales -> agropesa.api.partners "Queries buyers and factories" "ACL"
        agropesa.api.sales -> agropesa.api.purchases "Obtains the factory fruit lots" "ACL"
        agropesa.api.sales -> agropesa.api.inventory "Checks the available stock" "Stock port"
        agropesa.api.inventory -> agropesa.api.purchases "Purchased kilograms per grade" "ACL"
        agropesa.api.inventory -> agropesa.api.sales "Sold kilograms and settled lots" "ACL"
        agropesa.api.reports -> agropesa.api.purchases "Reads purchases"
        agropesa.api.reports -> agropesa.api.sales "Reads sales and shrinkage"
        agropesa.api.reports -> agropesa.api.inventory "Reads stock"
        agropesa.api.reports -> agropesa.api.catalog "Reads prices"
        agropesa.api.reports -> agropesa.api.accounts "Obtains the letterhead and logo"

        agropesa.api.accounts -> agropesa.db "Reads and writes" "JPA/JDBC"
        agropesa.api.partners -> agropesa.db "Reads and writes" "JPA/JDBC"
        agropesa.api.catalog -> agropesa.db "Reads and writes" "JPA/JDBC"
        agropesa.api.purchases -> agropesa.db "Reads and writes" "JPA/JDBC"
        agropesa.api.sales -> agropesa.db "Reads and writes" "JPA/JDBC"
        agropesa.api.inventory -> agropesa.db "Reads and writes" "JPA/JDBC"

        ghcr -> agropesa.api "Builds, tests and publishes the image"

        production = deploymentEnvironment "Production" {
            pages = deploymentNode "Cloudflare Pages" "Static hosting of the frontend, outside the VM" "Cloudflare" {
                spaInstance = containerInstance agropesa.spa
            }
            vm = deploymentNode "Google Cloud VM" "Small Linux server (2 GB RAM)" "Ubuntu, Docker Engine" {
                proxy = infrastructureNode "Caddy" "Only public entry point of the VM. HTTPS (Let's Encrypt) and reverse proxy to the API." "Docker, caddy:2-alpine"
                backup = infrastructureNode "Backup" "Daily database dump." "Docker, postgres:17-alpine"
                backend = deploymentNode "Backend container" "" "Docker, eclipse-temurin:25-jre" {
                    apiInstance = containerInstance agropesa.api
                }
                database = deploymentNode "Database container" "" "Docker, postgres:17-alpine, postgres-data volume" {
                    dbInstance = containerInstance agropesa.db
                }
            }
            production.vm.proxy -> production.vm.backend.apiInstance "Forwards every request" "HTTP"
            production.vm.backup -> production.vm.database.dbInstance "Dumps the database" "pg_dump"
        }
    }

    views {
        systemContext agropesa "Context" "Who uses AgroPesa and which external systems it interacts with." {
            include *
            include farmer buyer factory
            autoLayout lr
        }

        container agropesa "Containers" "Web application, API and database." {
            include *
            autoLayout lr
        }

        component agropesa.api "Components" "Modules of the modular monolith and how they integrate." {
            include *
            autoLayout tb
        }

        deployment agropesa production "Deployment" "Frontend on Cloudflare Pages; API, database, Caddy and backups with Docker Compose on one VM." {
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
            element "External" {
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
            element "Browser" {
                shape WebBrowser
            }
            element "Database" {
                shape Cylinder
                background #3F7D20
            }
            relationship "Relationship" {
                color #4B1D52
            }
        }
    }

}
