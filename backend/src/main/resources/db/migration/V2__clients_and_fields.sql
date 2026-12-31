-- Las claves foráneas incluyen organization_id para que la base rechace
-- cualquier relación entre datos de organizaciones distintas.

CREATE TABLE clients (
    id              UUID PRIMARY KEY,
    organization_id UUID         NOT NULL REFERENCES organizations (id),
    name            VARCHAR(120) NOT NULL,
    tax_id          VARCHAR(20),
    contact_name    VARCHAR(120),
    phone           VARCHAR(40),
    email           VARCHAR(254),
    notes           VARCHAR(1000),
    active          BOOLEAN      NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_clients_id_organization UNIQUE (id, organization_id)
);

CREATE INDEX ix_clients_organization_name ON clients (organization_id, name, id);

CREATE TABLE establishments (
    id              UUID PRIMARY KEY,
    organization_id UUID         NOT NULL REFERENCES organizations (id),
    client_id       UUID         NOT NULL,
    name            VARCHAR(120) NOT NULL,
    locality        VARCHAR(120),
    notes           VARCHAR(1000),
    active          BOOLEAN      NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_establishments_id_organization UNIQUE (id, organization_id),
    CONSTRAINT fk_establishments_client
        FOREIGN KEY (client_id, organization_id) REFERENCES clients (id, organization_id)
);

CREATE INDEX ix_establishments_organization_name ON establishments (organization_id, name, id);
CREATE INDEX ix_establishments_client ON establishments (client_id);

CREATE TABLE fields (
    id               UUID PRIMARY KEY,
    organization_id  UUID                     NOT NULL REFERENCES organizations (id),
    establishment_id UUID                     NOT NULL,
    name             VARCHAR(120)             NOT NULL,
    current_crop     VARCHAR(60),
    notes            VARCHAR(1000),
    boundary         geometry(Polygon, 4326)  NOT NULL,
    -- geography mide sobre el elipsoide: el resultado sale en m² y no en grados.
    area_hectares    NUMERIC(14, 2)           NOT NULL
        GENERATED ALWAYS AS (round((ST_Area(boundary::geography) / 10000)::numeric, 2)) STORED,
    active           BOOLEAN                  NOT NULL,
    created_at       TIMESTAMPTZ              NOT NULL,
    updated_at       TIMESTAMPTZ              NOT NULL,
    CONSTRAINT uk_fields_id_organization UNIQUE (id, organization_id),
    CONSTRAINT ck_fields_boundary_valid CHECK (ST_IsValid(boundary)),
    CONSTRAINT fk_fields_establishment
        FOREIGN KEY (establishment_id, organization_id) REFERENCES establishments (id, organization_id)
);

CREATE INDEX ix_fields_organization_name ON fields (organization_id, name, id);
CREATE INDEX ix_fields_establishment ON fields (establishment_id);
CREATE INDEX ix_fields_boundary ON fields USING GIST (boundary);
