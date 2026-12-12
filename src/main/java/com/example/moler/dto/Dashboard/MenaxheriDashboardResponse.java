package com.example.moler.dto.Dashboard;

import com.example.moler.dto.Tatimet.TvshLlogaritur;

import java.math.BigDecimal;

public record MenaxheriDashboardResponse(
        long puntoretAktiv,           // workers with status "a"
        long pjesmarrjetPaVerifikuara, // "nv" attendance on the manager's projects
        long projektetAktive,          // projects with status "e" or "w"
        BigDecimal pasqyra,            // sum of e_paguar (amount paid) from "cm" projects completed this month
        long nrKlienteve,              // total number of clients
        TvshLlogaritur pasqyraTvsh     // VAT on pasqyra; tvshAktiv=false and meTvsh = pasqyra when VAT is off
) {}
