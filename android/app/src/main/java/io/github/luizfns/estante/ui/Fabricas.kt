package io.github.luizfns.estante.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.luizfns.estante.EstanteApp
import io.github.luizfns.estante.ui.adicionar.BuscaNomeViewModel
import io.github.luizfns.estante.ui.adicionar.NovoLivroViewModel
import io.github.luizfns.estante.ui.ajustes.AjustesViewModel
import io.github.luizfns.estante.ui.compartilhar.CompartilharViewModel
import io.github.luizfns.estante.ui.biblioteca.BibliotecaViewModel
import io.github.luizfns.estante.ui.detalhe.DetalheViewModel
import io.github.luizfns.estante.ui.editar.EditarLivroViewModel
import io.github.luizfns.estante.ui.estatisticas.EstatisticasViewModel
import io.github.luizfns.estante.ui.pasta.PastaViewModel
import io.github.luizfns.estante.ui.scanner.ScannerViewModel

object Fabricas {
    val todas = viewModelFactory {
        initializer { BibliotecaViewModel(app().repositorio, app().preferencias) }
        initializer { ScannerViewModel(app().repositorio, app().preferencias) }
        initializer { BuscaNomeViewModel(app().repositorio, app().preferencias) }
        initializer { NovoLivroViewModel(app().repositorio, app().preferencias, createSavedStateHandle()) }
        initializer { CompartilharViewModel(app().repositorio, app().preferencias, createSavedStateHandle()) }
        initializer { EstatisticasViewModel(app().repositorio) }
        initializer { AjustesViewModel(app().preferencias, app().atualizador) }
        initializer { DetalheViewModel(app().repositorio, createSavedStateHandle()) }
        initializer { PastaViewModel(app().repositorio, createSavedStateHandle()) }
        initializer { EditarLivroViewModel(app().repositorio, createSavedStateHandle()) }
    }

    private fun androidx.lifecycle.viewmodel.CreationExtras.app() = this[APPLICATION_KEY] as EstanteApp
}
