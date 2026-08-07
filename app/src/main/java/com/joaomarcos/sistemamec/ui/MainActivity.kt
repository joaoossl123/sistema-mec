package com.joaomarcos.sistemamec.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.joaomarcos.sistemamec.R
import com.joaomarcos.sistemamec.ui.clientes.ClientesFragment
import com.joaomarcos.sistemamec.ui.config.ApiConfigFragment
import com.joaomarcos.sistemamec.ui.gestao.GestaoFragment
import com.joaomarcos.sistemamec.ui.os.OSFragment
import com.joaomarcos.sistemamec.ui.servidor.ServidorFragment
import com.joaomarcos.sistemamec.ui.veiculos.VeiculosFragment

class MainActivity : AppCompatActivity() {

    private val tabTags = mapOf(
        R.id.nav_clientes to TAG_CLIENTES,
        R.id.nav_veiculos to TAG_VEICULOS,
        R.id.nav_os to TAG_OS,
        R.id.nav_gestao to TAG_GESTAO,
        R.id.nav_servidor to TAG_SERVIDOR,
        R.id.nav_api to TAG_API,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbarMain)
        setSupportActionBar(toolbar)

        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNav)

        if (savedInstanceState == null) {
            bottomNav.selectedItemId = R.id.nav_clientes
            switchTab(R.id.nav_clientes, toolbar)
        } else {
            updateToolbarTitle(bottomNav.selectedItemId, toolbar)
        }

        bottomNav.setOnItemSelectedListener { item ->
            switchTab(item.itemId, toolbar)
            true
        }
    }

    private fun switchTab(menuId: Int, toolbar: MaterialToolbar) {
        val tag = tabTags[menuId] ?: return
        val transaction = supportFragmentManager.beginTransaction()

        tabTags.values.forEach { t ->
            supportFragmentManager.findFragmentByTag(t)?.let { transaction.hide(it) }
        }

        var fragment = supportFragmentManager.findFragmentByTag(tag)
        if (fragment == null) {
            fragment = createFragment(menuId)
            transaction.add(R.id.fragmentContainer, fragment, tag)
        } else {
            transaction.show(fragment)
        }
        transaction.commit()
        updateToolbarTitle(menuId, toolbar)
    }

    private fun updateToolbarTitle(menuId: Int, toolbar: MaterialToolbar) {
        toolbar.title = when (menuId) {
            R.id.nav_clientes -> getString(R.string.clientes)
            R.id.nav_veiculos -> getString(R.string.veiculos)
            R.id.nav_os -> getString(R.string.ordens_servico)
            R.id.nav_gestao -> getString(R.string.gestao_titulo)
            R.id.nav_servidor -> getString(R.string.servidor_titulo)
            R.id.nav_api -> getString(R.string.config_titulo)
            else -> getString(R.string.app_name)
        }
    }

    private fun createFragment(menuId: Int): Fragment = when (menuId) {
        R.id.nav_veiculos -> VeiculosFragment()
        R.id.nav_os -> OSFragment()
        R.id.nav_gestao -> GestaoFragment()
        R.id.nav_servidor -> ServidorFragment()
        R.id.nav_api -> ApiConfigFragment()
        else -> ClientesFragment()
    }

    companion object {
        private const val TAG_CLIENTES = "tab_clientes"
        private const val TAG_VEICULOS = "tab_veiculos"
        private const val TAG_OS = "tab_os"
        private const val TAG_GESTAO = "tab_gestao"
        private const val TAG_SERVIDOR = "tab_servidor"
        private const val TAG_API = "tab_api"
    }
}
