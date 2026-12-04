/****** Object:  Table [dbo].[kerkesat]    Script Date: 11/29/2026 6:15:44 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [dbo].[kerkesat](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[id_puntorit] [bigint] NULL,
	[id_menaxheri] [bigint] NULL,
	[titulli] [nvarchar](255) NOT NULL,
	[pershkrimi] [nvarchar](max) NULL,
	[statusi] [char](1) NOT NULL,
	[data_krijimit] [datetime2](7) NOT NULL,
	[data_aprovimit] [datetime2](7) NULL,
	[data_refuzimit] [datetime2](7) NULL,
	[pershkrimi_anulimit] [nvarchar](max) NULL,
	[pershkrimi_aprovimit] [nvarchar](max) NULL,
PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [dbo].[klienti]    Script Date: 11/29/2026 6:15:44 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [dbo].[klienti](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[emri] [nvarchar](100) NOT NULL,
	[mbiemri] [nvarchar](100) NOT NULL,
	[numri_i_telefonit] [nvarchar](20) NULL,
	[lokacioni] [nvarchar](255) NOT NULL,
PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY],
 CONSTRAINT [UQ_klienti_unique_details] UNIQUE NONCLUSTERED 
(
	[emri] ASC,
	[mbiemri] ASC,
	[lokacioni] ASC,
	[numri_i_telefonit] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [dbo].[materiali]    Script Date: 11/29/2026 6:15:44 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [dbo].[materiali](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[emri] [nvarchar](150) NOT NULL,
	[cmimi] [decimal](12, 2) NOT NULL,
	[kategoria] [nvarchar](20) NOT NULL,
 CONSTRAINT [PK_Materiali] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [dbo].[menaxheri]    Script Date: 11/29/2026 6:15:44 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [dbo].[menaxheri](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[emri] [nvarchar](100) NOT NULL,
	[mbiemri] [nvarchar](100) NOT NULL,
	[numri_telefonit] [nvarchar](20) NOT NULL,
	[email] [nvarchar](255) NULL,
	[data_krijimit] [datetime2](7) NOT NULL,
	[username] [nvarchar](100) NOT NULL,
	[password] [nvarchar](255) NOT NULL,
PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [dbo].[njoftimet]    Script Date: 11/29/2026 6:15:44 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [dbo].[njoftimet](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[id_puntorit] [bigint] NULL,
	[id_menaxherit] [bigint] NULL,
	[tipi] [nvarchar](50) NULL,
	[titulli] [nvarchar](100) NOT NULL,
	[mesazhi] [nvarchar](500) NOT NULL,
	[data_json] [nvarchar](1000) NULL,
	[eshte_lexuar] [bit] NOT NULL,
	[data_leximit] [datetime2](7) NULL,
	[data_krijimit] [datetime2](7) NOT NULL,
PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [dbo].[ofertat]    Script Date: 12/4/2026 ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [dbo].[ofertat](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[id_menaxherit] [bigint] NULL,
	[id_klientit] [bigint] NULL,
	[lokacioni] [nvarchar](255) NOT NULL,
	[siperfaqja] [decimal](10, 2) NOT NULL,
	[ambienti] [nvarchar](255) NULL,
	[pagesa] [decimal](18, 2) NOT NULL,
	[TVSH] [int] NULL,
	[data_krijimit] [datetime2](0) NOT NULL,
	[pershkrimi] [nvarchar](max) NULL,
 CONSTRAINT [PK_ofertat] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [dbo].[prezenca_puntoreve]    Script Date: 11/29/2026 6:15:44 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [dbo].[prezenca_puntoreve](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[id_puntorit] [bigint] NOT NULL,
	[dita] [date] NOT NULL,
	[lloji_orarit] [char](1) NOT NULL,
	[statusi] [char](2) NOT NULL,
	[arsyeja_anulimit] [nvarchar](max) NULL,
	[data_anulimit] [datetime2](7) NULL,
	[data_krijimit] [datetime2](7) NOT NULL,
	[pagesa_sot] [decimal](10, 2) NULL,
PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY],
 CONSTRAINT [UQ_prezenca_puntori_dita] UNIQUE NONCLUSTERED 
(
	[id_puntorit] ASC,
	[dita] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [dbo].[prezenca_puntoreve_detajet]    Script Date: 11/29/2026 6:15:44 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [dbo].[prezenca_puntoreve_detajet](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[id_prezenca_puntoreve] [bigint] NOT NULL,
	[id_projektit] [bigint] NULL,
PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [dbo].[projekti]    Script Date: 11/29/2026 6:15:44 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [dbo].[projekti](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[emri] [nvarchar](150) NOT NULL,
	[lokacioni] [nvarchar](255) NOT NULL,
	[kerkesa] [nvarchar](max) NULL,
	[statusi] [char](2) NOT NULL,
	[data_krijimit] [datetime2](7) NOT NULL,
	[prioriteti] [char](1) NOT NULL,
	[statusi_projektit] [char](2) NOT NULL,
	[data_fillimit_te_planifikuar] [date] NULL,
	[data_perfundimit_te_planifikuar] [date] NULL,
	[ambienti] [char](2) NOT NULL,
	[id_klientit] [bigint] NULL,
PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [dbo].[projekti_Detajet]    Script Date: 11/29/2026 6:15:44 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [dbo].[projekti_Detajet](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[id_projektit] [bigint] NOT NULL,
	[m2] [decimal](10, 2) NOT NULL,
	[pagesa] [decimal](12, 2) NOT NULL,
	[pershkrimi] [nvarchar](max) NULL,
	[dita_fillimit] [datetime2](7) NULL,
	[dita_anulimit] [datetime2](7) NULL,
	[dita_perfundimit] [datetime2](7) NULL,
	[pershkrimi_anulimit] [nvarchar](max) NULL,
PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY],
 CONSTRAINT [UQ_Projekti_Detajet_IdProjektit] UNIQUE NONCLUSTERED 
(
	[id_projektit] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY] TEXTIMAGE_ON [PRIMARY]
GO
/****** Object:  Table [dbo].[projekti_materiali]    Script Date: 11/29/2026 6:15:44 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [dbo].[projekti_materiali](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[id_projektit] [bigint] NOT NULL,
	[id_materialit] [bigint] NOT NULL,
	[sasia] [decimal](12, 2) NOT NULL,
	[cmimi_ne_momentin_e_perdorimit] [decimal](12, 2) NOT NULL,
 CONSTRAINT [PK_Projekti_Materiali] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [dbo].[projekti_prezenca_menaxheret]    Script Date: 11/29/2026 6:15:44 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [dbo].[projekti_prezenca_menaxheret](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[id_projektit] [bigint] NOT NULL,
	[id_menaxherit] [bigint] NOT NULL,
 CONSTRAINT [PK_Projekti_Prezenca_Menaxheret] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY],
 CONSTRAINT [UQ_PPM_Projekti_Menaxheri] UNIQUE NONCLUSTERED 
(
	[id_projektit] ASC,
	[id_menaxherit] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [dbo].[projekti_prezenca_puntoret]    Script Date: 11/29/2026 6:15:44 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [dbo].[projekti_prezenca_puntoret](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[id_projektit] [bigint] NOT NULL,
	[id_puntorit] [bigint] NOT NULL,
 CONSTRAINT [PK_Projekti_Prezenca_Puntoret] PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY],
 CONSTRAINT [UQ_PPP_Projekti_Puntori] UNIQUE NONCLUSTERED 
(
	[id_projektit] ASC,
	[id_puntorit] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [dbo].[puntori]    Script Date: 11/29/2026 6:15:44 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [dbo].[puntori](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[emri] [nvarchar](100) NOT NULL,
	[mbiemri] [nvarchar](100) NOT NULL,
	[numri_telefonit] [nvarchar](20) NOT NULL,
	[pozita] [char](2) NOT NULL,
	[rroga_ditore] [decimal](10, 2) NOT NULL,
	[data_krijimit] [datetime2](7) NOT NULL,
	[username] [nvarchar](100) NOT NULL,
	[password] [nvarchar](255) NOT NULL,
	[statusi] [char](2) NOT NULL,
	[data_e_deaktivizimit] [datetime2](7) NULL,
PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [dbo].[push_tokens]    Script Date: 11/29/2026 6:15:44 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [dbo].[push_tokens](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[id_puntorit] [bigint] NULL,
	[id_menaxherit] [bigint] NULL,
	[expo_token] [nvarchar](255) NOT NULL,
	[platform] [char](1) NULL,
	[data_krijimit] [datetime2](7) NULL,
	[data_perditesimit] [datetime2](7) NULL,
PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY],
UNIQUE NONCLUSTERED 
(
	[expo_token] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
/****** Object:  Table [dbo].[tatimet]    Script Date: 11/29/2026 6:15:44 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TABLE [dbo].[tatimet](
	[id] [bigint] IDENTITY(1,1) NOT NULL,
	[lloji] [varchar](30) NOT NULL,
	[perqindja] [decimal](5, 2) NOT NULL,
	[kufiri_poshtem] [decimal](12, 2) NULL,
	[kufiri_siperm] [decimal](12, 2) NULL,
	[data_fillimit] [date] NOT NULL,
	[data_mbarimit] [date] NULL,
PRIMARY KEY CLUSTERED 
(
	[id] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY],
 CONSTRAINT [UQ_tatimet] UNIQUE NONCLUSTERED 
(
	[lloji] ASC,
	[kufiri_poshtem] ASC,
	[data_fillimit] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_Menaxheri_Username]    Script Date: 11/29/2026 6:15:44 PM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_Menaxheri_Username] ON [dbo].[menaxheri]
(
	[username] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [ix_njoftimet_menaxheri]    Script Date: 11/29/2026 6:15:44 PM ******/
CREATE NONCLUSTERED INDEX [ix_njoftimet_menaxheri] ON [dbo].[njoftimet]
(
	[id_menaxherit] ASC,
	[data_krijimit] DESC
)WITH (STATISTICS_NORECOMPUTE = OFF, DROP_EXISTING = OFF, ONLINE = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [ix_njoftimet_puntori]    Script Date: 11/29/2026 6:15:44 PM ******/
CREATE NONCLUSTERED INDEX [ix_njoftimet_puntori] ON [dbo].[njoftimet]
(
	[id_puntorit] ASC,
	[data_krijimit] DESC
)WITH (STATISTICS_NORECOMPUTE = OFF, DROP_EXISTING = OFF, ONLINE = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [IX_prezenca_statusi_dita]    Script Date: 11/29/2026 6:15:44 PM ******/
CREATE NONCLUSTERED INDEX [IX_prezenca_statusi_dita] ON [dbo].[prezenca_puntoreve]
(
	[statusi] ASC,
	[dita] DESC
)
INCLUDE([id_puntorit]) WITH (STATISTICS_NORECOMPUTE = OFF, DROP_EXISTING = OFF, ONLINE = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_prezenca_detajet_prezenca]    Script Date: 11/29/2026 6:15:44 PM ******/
CREATE NONCLUSTERED INDEX [IX_prezenca_detajet_prezenca] ON [dbo].[prezenca_puntoreve_detajet]
(
	[id_prezenca_puntoreve] ASC,
	[id_projektit] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, DROP_EXISTING = OFF, ONLINE = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_prezenca_detajet_projekti]    Script Date: 11/29/2026 6:15:44 PM ******/
CREATE NONCLUSTERED INDEX [IX_prezenca_detajet_projekti] ON [dbo].[prezenca_puntoreve_detajet]
(
	[id_projektit] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, DROP_EXISTING = OFF, ONLINE = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_projekti_klienti]    Script Date: 11/29/2026 6:15:44 PM ******/
CREATE NONCLUSTERED INDEX [IX_projekti_klienti] ON [dbo].[projekti]
(
	[id_klientit] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, DROP_EXISTING = OFF, ONLINE = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [IX_projekti_statusi]    Script Date: 11/29/2026 6:15:44 PM ******/
CREATE NONCLUSTERED INDEX [IX_projekti_statusi] ON [dbo].[projekti]
(
	[statusi] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, DROP_EXISTING = OFF, ONLINE = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_projekti_materiali_projekti]    Script Date: 11/29/2026 6:15:44 PM ******/
CREATE NONCLUSTERED INDEX [IX_projekti_materiali_projekti] ON [dbo].[projekti_materiali]
(
	[id_projektit] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, DROP_EXISTING = OFF, ONLINE = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_ppm_menaxheri]    Script Date: 11/29/2026 6:15:44 PM ******/
CREATE NONCLUSTERED INDEX [IX_ppm_menaxheri] ON [dbo].[projekti_prezenca_menaxheret]
(
	[id_menaxherit] ASC,
	[id_projektit] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, DROP_EXISTING = OFF, ONLINE = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_ppm_projekti]    Script Date: 11/29/2026 6:15:44 PM ******/
CREATE NONCLUSTERED INDEX [IX_ppm_projekti] ON [dbo].[projekti_prezenca_menaxheret]
(
	[id_projektit] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, DROP_EXISTING = OFF, ONLINE = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_ppp_projekti]    Script Date: 11/29/2026 6:15:44 PM ******/
CREATE NONCLUSTERED INDEX [IX_ppp_projekti] ON [dbo].[projekti_prezenca_puntoret]
(
	[id_projektit] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, DROP_EXISTING = OFF, ONLINE = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
/****** Object:  Index [IX_ppp_puntori]    Script Date: 11/29/2026 6:15:44 PM ******/
CREATE NONCLUSTERED INDEX [IX_ppp_puntori] ON [dbo].[projekti_prezenca_puntoret]
(
	[id_puntorit] ASC,
	[id_projektit] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, DROP_EXISTING = OFF, ONLINE = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
SET ANSI_PADDING ON
GO
/****** Object:  Index [UX_Puntori_Username]    Script Date: 11/29/2026 6:15:44 PM ******/
CREATE UNIQUE NONCLUSTERED INDEX [UX_Puntori_Username] ON [dbo].[puntori]
(
	[username] ASC
)WITH (STATISTICS_NORECOMPUTE = OFF, IGNORE_DUP_KEY = OFF, DROP_EXISTING = OFF, ONLINE = OFF, OPTIMIZE_FOR_SEQUENTIAL_KEY = OFF) ON [PRIMARY]
GO
ALTER TABLE [dbo].[kerkesat] ADD  CONSTRAINT [DF_kerkesat_statusi]  DEFAULT ('w') FOR [statusi]
GO
ALTER TABLE [dbo].[kerkesat] ADD  CONSTRAINT [DF_kerkesat_data_krijimit]  DEFAULT (sysdatetime()) FOR [data_krijimit]
GO
ALTER TABLE [dbo].[menaxheri] ADD  DEFAULT (sysdatetime()) FOR [data_krijimit]
GO
ALTER TABLE [dbo].[njoftimet] ADD  DEFAULT ((0)) FOR [eshte_lexuar]
GO
ALTER TABLE [dbo].[njoftimet] ADD  DEFAULT (sysutcdatetime()) FOR [data_krijimit]
GO
ALTER TABLE [dbo].[ofertat] ADD  CONSTRAINT [DF_ofertat_data_krijimit]  DEFAULT (sysdatetime()) FOR [data_krijimit]
GO
ALTER TABLE [dbo].[prezenca_puntoreve] ADD  DEFAULT ('nv') FOR [statusi]
GO
ALTER TABLE [dbo].[prezenca_puntoreve] ADD  DEFAULT (sysdatetime()) FOR [data_krijimit]
GO
ALTER TABLE [dbo].[projekti] ADD  DEFAULT ('e') FOR [statusi]
GO
ALTER TABLE [dbo].[projekti] ADD  DEFAULT (sysdatetime()) FOR [data_krijimit]
GO
ALTER TABLE [dbo].[projekti] ADD  CONSTRAINT [DF_Projekti_Prioriteti]  DEFAULT ('s') FOR [prioriteti]
GO
ALTER TABLE [dbo].[projekti] ADD  CONSTRAINT [DF_Projekti_StatusiProjektit]  DEFAULT ('a') FOR [statusi_projektit]
GO
ALTER TABLE [dbo].[projekti] ADD  CONSTRAINT [DF_Projekti_Ambienti]  DEFAULT ('m') FOR [ambienti]
GO
ALTER TABLE [dbo].[projekti_materiali] ADD  CONSTRAINT [DF_Projekti_Materiali_Sasia]  DEFAULT ((1)) FOR [sasia]
GO
ALTER TABLE [dbo].[projekti_materiali] ADD  CONSTRAINT [DF_Projekti_Materiali_Cmimi]  DEFAULT ((0)) FOR [cmimi_ne_momentin_e_perdorimit]
GO
ALTER TABLE [dbo].[puntori] ADD  DEFAULT (sysdatetime()) FOR [data_krijimit]
GO
ALTER TABLE [dbo].[puntori] ADD  CONSTRAINT [DF_Puntori_Statusi]  DEFAULT ('a') FOR [statusi]
GO
ALTER TABLE [dbo].[push_tokens] ADD  DEFAULT (sysutcdatetime()) FOR [data_krijimit]
GO
ALTER TABLE [dbo].[push_tokens] ADD  DEFAULT (sysutcdatetime()) FOR [data_perditesimit]
GO
ALTER TABLE [dbo].[kerkesat]  WITH CHECK ADD  CONSTRAINT [FK_kerkesat_menaxheri] FOREIGN KEY([id_menaxheri])
REFERENCES [dbo].[menaxheri] ([id])
GO
ALTER TABLE [dbo].[kerkesat] CHECK CONSTRAINT [FK_kerkesat_menaxheri]
GO
ALTER TABLE [dbo].[kerkesat]  WITH CHECK ADD  CONSTRAINT [FK_kerkesat_puntori] FOREIGN KEY([id_puntorit])
REFERENCES [dbo].[puntori] ([id])
GO
ALTER TABLE [dbo].[kerkesat] CHECK CONSTRAINT [FK_kerkesat_puntori]
GO
ALTER TABLE [dbo].[njoftimet]  WITH CHECK ADD FOREIGN KEY([id_menaxherit])
REFERENCES [dbo].[menaxheri] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [dbo].[njoftimet]  WITH CHECK ADD FOREIGN KEY([id_puntorit])
REFERENCES [dbo].[puntori] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [dbo].[ofertat]  WITH CHECK ADD  CONSTRAINT [FK_ofertat_klienti] FOREIGN KEY([id_klientit])
REFERENCES [dbo].[klienti] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [dbo].[ofertat] CHECK CONSTRAINT [FK_ofertat_klienti]
GO
ALTER TABLE [dbo].[ofertat]  WITH CHECK ADD  CONSTRAINT [FK_ofertat_menaxheri] FOREIGN KEY([id_menaxherit])
REFERENCES [dbo].[menaxheri] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [dbo].[ofertat] CHECK CONSTRAINT [FK_ofertat_menaxheri]
GO
ALTER TABLE [dbo].[prezenca_puntoreve]  WITH CHECK ADD  CONSTRAINT [FK_Prezenca_Puntori] FOREIGN KEY([id_puntorit])
REFERENCES [dbo].[puntori] ([id])
GO
ALTER TABLE [dbo].[prezenca_puntoreve] CHECK CONSTRAINT [FK_Prezenca_Puntori]
GO
ALTER TABLE [dbo].[prezenca_puntoreve_detajet]  WITH CHECK ADD  CONSTRAINT [FK_prezenca_puntoreve_detajet_prezenca] FOREIGN KEY([id_prezenca_puntoreve])
REFERENCES [dbo].[prezenca_puntoreve] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [dbo].[prezenca_puntoreve_detajet] CHECK CONSTRAINT [FK_prezenca_puntoreve_detajet_prezenca]
GO
ALTER TABLE [dbo].[prezenca_puntoreve_detajet]  WITH CHECK ADD  CONSTRAINT [FK_prezenca_puntoreve_detajet_projekti] FOREIGN KEY([id_projektit])
REFERENCES [dbo].[projekti] ([id])
ON DELETE SET NULL
GO
ALTER TABLE [dbo].[prezenca_puntoreve_detajet] CHECK CONSTRAINT [FK_prezenca_puntoreve_detajet_projekti]
GO
ALTER TABLE [dbo].[projekti]  WITH CHECK ADD  CONSTRAINT [FK_projekti_klienti] FOREIGN KEY([id_klientit])
REFERENCES [dbo].[klienti] ([id])
GO
ALTER TABLE [dbo].[projekti] CHECK CONSTRAINT [FK_projekti_klienti]
GO
ALTER TABLE [dbo].[projekti_Detajet]  WITH CHECK ADD  CONSTRAINT [FK_Projekti_Detajet_Projekti] FOREIGN KEY([id_projektit])
REFERENCES [dbo].[projekti] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [dbo].[projekti_Detajet] CHECK CONSTRAINT [FK_Projekti_Detajet_Projekti]
GO
ALTER TABLE [dbo].[projekti_materiali]  WITH CHECK ADD  CONSTRAINT [FK_Projekti_Materiali_Materiali] FOREIGN KEY([id_materialit])
REFERENCES [dbo].[materiali] ([id])
GO
ALTER TABLE [dbo].[projekti_materiali] CHECK CONSTRAINT [FK_Projekti_Materiali_Materiali]
GO
ALTER TABLE [dbo].[projekti_materiali]  WITH CHECK ADD  CONSTRAINT [FK_Projekti_Materiali_Projekti] FOREIGN KEY([id_projektit])
REFERENCES [dbo].[projekti] ([id])
GO
ALTER TABLE [dbo].[projekti_materiali] CHECK CONSTRAINT [FK_Projekti_Materiali_Projekti]
GO
ALTER TABLE [dbo].[projekti_prezenca_menaxheret]  WITH CHECK ADD  CONSTRAINT [FK_PPM_Menaxheri] FOREIGN KEY([id_menaxherit])
REFERENCES [dbo].[menaxheri] ([id])
GO
ALTER TABLE [dbo].[projekti_prezenca_menaxheret] CHECK CONSTRAINT [FK_PPM_Menaxheri]
GO
ALTER TABLE [dbo].[projekti_prezenca_menaxheret]  WITH CHECK ADD  CONSTRAINT [FK_PPM_Projekti] FOREIGN KEY([id_projektit])
REFERENCES [dbo].[projekti] ([id])
GO
ALTER TABLE [dbo].[projekti_prezenca_menaxheret] CHECK CONSTRAINT [FK_PPM_Projekti]
GO
ALTER TABLE [dbo].[projekti_prezenca_puntoret]  WITH CHECK ADD  CONSTRAINT [FK_PPP_Projekti] FOREIGN KEY([id_projektit])
REFERENCES [dbo].[projekti] ([id])
GO
ALTER TABLE [dbo].[projekti_prezenca_puntoret] CHECK CONSTRAINT [FK_PPP_Projekti]
GO
ALTER TABLE [dbo].[projekti_prezenca_puntoret]  WITH CHECK ADD  CONSTRAINT [FK_PPP_Puntori] FOREIGN KEY([id_puntorit])
REFERENCES [dbo].[puntori] ([id])
GO
ALTER TABLE [dbo].[projekti_prezenca_puntoret] CHECK CONSTRAINT [FK_PPP_Puntori]
GO
ALTER TABLE [dbo].[push_tokens]  WITH CHECK ADD FOREIGN KEY([id_menaxherit])
REFERENCES [dbo].[menaxheri] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [dbo].[push_tokens]  WITH CHECK ADD FOREIGN KEY([id_puntorit])
REFERENCES [dbo].[puntori] ([id])
ON DELETE CASCADE
GO
ALTER TABLE [dbo].[kerkesat]  WITH CHECK ADD  CONSTRAINT [CK_kerkesat_statusi] CHECK  (([statusi]='d' OR [statusi]='a' OR [statusi]='w'))
GO
ALTER TABLE [dbo].[kerkesat] CHECK CONSTRAINT [CK_kerkesat_statusi]
GO
ALTER TABLE [dbo].[materiali]  WITH CHECK ADD  CONSTRAINT [CK_Materiali_Cmimi] CHECK  (([cmimi]>=(0)))
GO
ALTER TABLE [dbo].[materiali] CHECK CONSTRAINT [CK_Materiali_Cmimi]
GO
ALTER TABLE [dbo].[materiali]  WITH CHECK ADD  CONSTRAINT [CK_Materiali_Kategoria] CHECK  (([kategoria]='tjeter' OR [kategoria]='knauf' OR [kategoria]='glet' OR [kategoria]='mrezh' OR [kategoria]='izolim' OR [kategoria]='ngjyre' OR [kategoria]='stiropor' OR [kategoria]='kende' OR [kategoria]='llac'))
GO
ALTER TABLE [dbo].[materiali] CHECK CONSTRAINT [CK_Materiali_Kategoria]
GO
ALTER TABLE [dbo].[njoftimet]  WITH CHECK ADD  CONSTRAINT [ck_njoftim_marresi] CHECK  (([id_puntorit] IS NOT NULL AND [id_menaxherit] IS NULL OR [id_puntorit] IS NULL AND [id_menaxherit] IS NOT NULL))
GO
ALTER TABLE [dbo].[njoftimet] CHECK CONSTRAINT [ck_njoftim_marresi]
GO
ALTER TABLE [dbo].[prezenca_puntoreve]  WITH CHECK ADD CHECK  (([lloji_orarit]='h' OR [lloji_orarit]='f'))
GO
ALTER TABLE [dbo].[prezenca_puntoreve]  WITH CHECK ADD  CONSTRAINT [CK_prezenca_puntoreve_statusi] CHECK  (([statusi]='c' OR [statusi]='nv' OR [statusi]='v'))
GO
ALTER TABLE [dbo].[prezenca_puntoreve] CHECK CONSTRAINT [CK_prezenca_puntoreve_statusi]
GO
ALTER TABLE [dbo].[projekti]  WITH CHECK ADD  CONSTRAINT [CK_Projekti_Ambienti] CHECK  (([ambienti]='mx' OR [ambienti]='j' OR [ambienti]='m'))
GO
ALTER TABLE [dbo].[projekti] CHECK CONSTRAINT [CK_Projekti_Ambienti]
GO
ALTER TABLE [dbo].[projekti]  WITH CHECK ADD  CONSTRAINT [CK_Projekti_Prioriteti] CHECK  (([prioriteti]='s' OR [prioriteti]='p'))
GO
ALTER TABLE [dbo].[projekti] CHECK CONSTRAINT [CK_Projekti_Prioriteti]
GO
ALTER TABLE [dbo].[projekti]  WITH CHECK ADD  CONSTRAINT [CK_Projekti_Statusi] CHECK  (([statusi]='w' OR [statusi]='c' OR [statusi]='e' OR [statusi]='cm'))
GO
ALTER TABLE [dbo].[projekti] CHECK CONSTRAINT [CK_Projekti_Statusi]
GO
ALTER TABLE [dbo].[projekti]  WITH CHECK ADD  CONSTRAINT [CK_Projekti_StatusiProjektit] CHECK  (([statusi_projektit]='ja' OR [statusi_projektit]='a'))
GO
ALTER TABLE [dbo].[projekti] CHECK CONSTRAINT [CK_Projekti_StatusiProjektit]
GO
ALTER TABLE [dbo].[projekti_Detajet]  WITH CHECK ADD  CONSTRAINT [CK_Projekti_Detajet_M2] CHECK  (([m2]>=(0)))
GO
ALTER TABLE [dbo].[projekti_Detajet] CHECK CONSTRAINT [CK_Projekti_Detajet_M2]
GO
ALTER TABLE [dbo].[projekti_Detajet]  WITH CHECK ADD  CONSTRAINT [CK_Projekti_Detajet_Pagesa] CHECK  (([pagesa]>=(0)))
GO
ALTER TABLE [dbo].[projekti_Detajet] CHECK CONSTRAINT [CK_Projekti_Detajet_Pagesa]
GO
ALTER TABLE [dbo].[puntori]  WITH CHECK ADD CHECK  (([pozita]='m' OR [pozita]='nm' OR [pozita]='p'))
GO
ALTER TABLE [dbo].[puntori]  WITH CHECK ADD CHECK  (([rroga_ditore]>=(0)))
GO
ALTER TABLE [dbo].[puntori]  WITH CHECK ADD  CONSTRAINT [CK_Puntori_Statusi] CHECK  (([statusi]='ja' OR [statusi]='a'))
GO
ALTER TABLE [dbo].[puntori] CHECK CONSTRAINT [CK_Puntori_Statusi]
GO
ALTER TABLE [dbo].[push_tokens]  WITH CHECK ADD  CONSTRAINT [ck_push_owner] CHECK  (([id_puntorit] IS NOT NULL AND [id_menaxherit] IS NULL OR [id_puntorit] IS NULL AND [id_menaxherit] IS NOT NULL))
GO
ALTER TABLE [dbo].[push_tokens] CHECK CONSTRAINT [ck_push_owner]
GO
ALTER TABLE [dbo].[tatimet]  WITH CHECK ADD CHECK  (([perqindja]>=(0) AND [perqindja]<=(100)))
GO
/****** Object:  Trigger [dbo].[TR_kerkesat_statusi_dates]    Script Date: 11/29/2026 6:15:44 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TRIGGER [dbo].[TR_kerkesat_statusi_dates]
ON [dbo].[kerkesat]
AFTER INSERT, UPDATE
AS
BEGIN
    SET NOCOUNT ON;

    UPDATE k
    SET
        data_aprovimit =
            CASE
                WHEN i.statusi = 'a' AND k.data_aprovimit IS NULL
                    THEN SYSDATETIME()
                WHEN i.statusi <> 'a'
                    THEN NULL
                ELSE k.data_aprovimit
            END,

        data_refuzimit =
            CASE
                WHEN i.statusi = 'd' AND k.data_refuzimit IS NULL
                    THEN SYSDATETIME()
                WHEN i.statusi <> 'd'
                    THEN NULL
                ELSE k.data_refuzimit
            END
    FROM kerkesat k
    INNER JOIN inserted i ON i.id = k.id;
END;
GO
ALTER TABLE [dbo].[kerkesat] ENABLE TRIGGER [TR_kerkesat_statusi_dates]
GO
/****** Object:  Trigger [dbo].[TR_prezenca_puntoreve_data_anulimit]    Script Date: 11/29/2026 6:15:44 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TRIGGER [dbo].[TR_prezenca_puntoreve_data_anulimit]
ON [dbo].[prezenca_puntoreve]
AFTER UPDATE
AS
BEGIN
    SET NOCOUNT ON;

    UPDATE p
    SET data_anulimit = SYSDATETIME()
    FROM prezenca_puntoreve p
    INNER JOIN inserted i ON p.id = i.id
    INNER JOIN deleted d ON d.id = i.id
    WHERE i.statusi = 'c'
      AND d.statusi <> 'c';
END;
GO
ALTER TABLE [dbo].[prezenca_puntoreve] ENABLE TRIGGER [TR_prezenca_puntoreve_data_anulimit]
GO
/****** Object:  Trigger [dbo].[trg_pagesa_sot]    Script Date: 11/29/2026 6:15:45 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
-- 3. Create or replace the trigger
CREATE   TRIGGER [dbo].[trg_pagesa_sot]
ON [dbo].[prezenca_puntoreve]
AFTER INSERT, UPDATE
AS
BEGIN
    SET NOCOUNT ON;

    IF UPDATE(lloji_orarit) OR UPDATE(id_puntorit)
    BEGIN
        UPDATE pp
        SET pp.pagesa_sot = CASE
                WHEN UPPER(i.lloji_orarit) = 'f' THEN p.rroga_ditore
                WHEN UPPER(i.lloji_orarit) = 'h' THEN p.rroga_ditore / 2
            END
        FROM prezenca_puntoreve pp
        JOIN inserted i ON i.id = pp.id   -- your primary key
        JOIN puntori p  ON p.id = i.id_puntorit;
    END
END;
GO
ALTER TABLE [dbo].[prezenca_puntoreve] ENABLE TRIGGER [trg_pagesa_sot]
GO
/****** Object:  Trigger [dbo].[TR_Projekti_Statusi_Detajet]    Script Date: 11/29/2026 6:15:45 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE   TRIGGER [dbo].[TR_Projekti_Statusi_Detajet]
ON [dbo].[projekti]
AFTER UPDATE
AS
BEGIN
    SET NOCOUNT ON;

    UPDATE pd
    SET
        dita_fillimit =
            CASE
                WHEN i.statusi = 'e'
                     AND d.statusi <> 'e'
                     AND pd.dita_fillimit IS NULL
                THEN SYSDATETIME()
                ELSE pd.dita_fillimit
            END,

        dita_perfundimit =
            CASE
                WHEN i.statusi = 'cm'
                     AND d.statusi <> 'cm'
                     AND pd.dita_perfundimit IS NULL
                THEN SYSDATETIME()
                ELSE pd.dita_perfundimit
            END

    FROM dbo.projekti_Detajet pd
    INNER JOIN inserted i
        ON pd.id_projektit = i.id
    INNER JOIN deleted d
        ON d.id = i.id

    WHERE
        (i.statusi = 'e' AND d.statusi <> 'e'
         AND pd.dita_fillimit IS NULL)

        OR

        (i.statusi = 'cm' AND d.statusi <> 'cm'
         AND pd.dita_perfundimit IS NULL);
END;

GO
ALTER TABLE [dbo].[projekti] ENABLE TRIGGER [TR_Projekti_Statusi_Detajet]
GO
/****** Object:  Trigger [dbo].[TR_Projekti_Materiali_Cmimi]    Script Date: 11/29/2026 6:15:45 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE   TRIGGER [dbo].[TR_Projekti_Materiali_Cmimi]
ON [dbo].[projekti_materiali]
AFTER INSERT
AS
BEGIN
    SET NOCOUNT ON;

    UPDATE pm
    SET cmimi_ne_momentin_e_perdorimit = m.cmimi
    FROM dbo.projekti_materiali pm
    INNER JOIN inserted i
        ON pm.id = i.id
    INNER JOIN dbo.materiali m
        ON m.id = i.id_materialit;
END;

GO
ALTER TABLE [dbo].[projekti_materiali] ENABLE TRIGGER [TR_Projekti_Materiali_Cmimi]
GO
/****** Object:  Trigger [dbo].[trg_employee_deactivation]    Script Date: 11/29/2026 6:15:45 PM ******/
SET ANSI_NULLS ON
GO
SET QUOTED_IDENTIFIER ON
GO
CREATE TRIGGER [dbo].[trg_employee_deactivation]
ON [dbo].[puntori]
AFTER UPDATE
AS
BEGIN
    SET NOCOUNT ON;

    UPDATE e
    SET data_e_deaktivizimit =
        CASE
            WHEN i.statusi = 'ja' AND d.statusi <> 'ja'
                THEN SYSDATETIME()
            WHEN i.statusi <> 'ja'
                THEN NULL
            ELSE e.data_e_deaktivizimit
        END
    FROM puntori e
    INNER JOIN inserted i ON e.id = i.id
    INNER JOIN deleted d ON e.id = d.id;
END;
GO
ALTER TABLE [dbo].[puntori] ENABLE TRIGGER [trg_employee_deactivation]
GO
