package com.joaomarcos.sistemamec.data.vehicle

data class PlateLookupResult(
    val marca: String,
    val modelo: String,
    val ano: String,
    val cor: String
)

interface PlateLookupService {
    suspend fun lookup(placa: String): PlateLookupResult?
}
