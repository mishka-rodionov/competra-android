package com.competra.ui.labels

import androidx.annotation.StringRes
import com.competra.domain.models.KindOfSport
import com.competra.domain.models.ResultStatus
import com.competra.resources.R

/** Название вида спорта для показа пользователю. [KindOfSport.name] — служебное имя для БД и API. */
@StringRes
fun KindOfSport.labelRes(): Int = when (this) {
    KindOfSport.Orienteering -> R.string.filter_sport_orienteering
    KindOfSport.CrossCountrySki -> R.string.filter_sport_cross_country_ski
    KindOfSport.TrailRunning -> R.string.filter_sport_trail_running
}

/** Короткая подпись статуса результата для показа пользователю. `name` — служебное имя для БД и API. */
@StringRes
fun ResultStatus.labelRes(): Int = when (this) {
    ResultStatus.REGISTERED -> R.string.result_status_registered
    ResultStatus.STARTED -> R.string.result_status_started
    ResultStatus.FINISHED -> R.string.result_status_finished
    ResultStatus.DSQ -> R.string.result_status_dsq
    ResultStatus.DNS -> R.string.result_status_dns
    ResultStatus.DNF -> R.string.result_status_dnf
    ResultStatus.OVERTIME -> R.string.result_status_overtime
}
