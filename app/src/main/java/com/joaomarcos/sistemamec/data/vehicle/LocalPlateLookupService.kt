package com.joaomarcos.sistemamec.data.vehicle

/**
 * Ponto de extensao para API de consulta de placa.
 * Troque esta implementacao por uma chamada HTTP quando integrar a API real.
 */
class LocalPlateLookupService : PlateLookupService {
    override suspend fun lookup(placa: String): PlateLookupResult? {
        return null
    }
}
