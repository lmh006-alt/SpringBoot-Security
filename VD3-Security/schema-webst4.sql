SET XACT_ABORT ON;
BEGIN TRANSACTION;
IF DB_NAME() <> N'webst4'
    THROW 50001, 'Run this script against webst4.', 1;

IF OBJECT_ID(N'dbo.products', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.products (
        id bigint IDENTITY PRIMARY KEY,
        name nvarchar(500) NOT NULL,
        description nvarchar(500) NULL,
        price decimal(18,2) NOT NULL,
        image_url varchar(1000) NULL,
        image_public_id varchar(255) NULL,
        user_id bigint NOT NULL REFERENCES dbo.users(id),
        created_at datetime2 NOT NULL,
        CONSTRAINT ck_vd3_product_price CHECK (price >= 0)
    );
    CREATE INDEX idx_products_name ON dbo.products(name);
    CREATE INDEX idx_products_user_id ON dbo.products(user_id);
END;

IF OBJECT_ID(N'dbo.otp_tokens', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.otp_tokens (
        id bigint IDENTITY PRIMARY KEY,
        email varchar(150) NOT NULL,
        otp_hash varchar(100) NOT NULL,
        type varchar(30) NOT NULL,
        expires_at datetime2 NOT NULL,
        attempts int NOT NULL,
        used bit NOT NULL,
        created_at datetime2 NOT NULL
    );
    CREATE INDEX idx_otp_email_type ON dbo.otp_tokens(email, type, id);
END;
COMMIT TRANSACTION;
