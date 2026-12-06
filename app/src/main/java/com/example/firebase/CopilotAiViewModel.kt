package com.example.firebase

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

sealed interface CopilotUiState {
    data object Idle : CopilotUiState
    data object Loading : CopilotUiState
    data class Streaming(val text: String) : CopilotUiState
    data class Success(val text: String) : CopilotUiState
    data class Error(val message: String) : CopilotUiState
}

class CopilotAiViewModel : ViewModel() {

    private val model by lazy {
        Firebase.ai.generativeModel("gemini-3.8-flash")
    }

    private val _uiState = MutableStateFlow<CopilotUiState>(CopilotUiState.Idle)
    val uiState: StateFlow<CopilotUiState> = _uiState.asStateFlow()

    fun askCopilot(
        question: String,
        contextSummary: String,
    ) {
        val cleanQuestion = question.trim()
        if (cleanQuestion.isEmpty()) {
            _uiState.value = CopilotUiState.Error("Digite ou escolha uma pergunta para o Copiloto IA.")
            return
        }

        val fullPrompt = """
            Você é o Copiloto IA especialista em transporte rodoviário brasileiro do simulador "Rota Brasil: Carga Pesada".
            Responda em português do Brasil, de forma prática, direta e curta (máximo 5 tópicos curtos ou 2 parágrafos).
            Use a telemetria atual do caminhoneiro para dar dicas úteis de economia de diesel, freio motor em serras, clima, descanso e lucro de fretes:
            Contexto atual: $contextSummary

            Pergunta do motorista: $cleanQuestion
        """.trimIndent()

        viewModelScope.launch {
            _uiState.value = CopilotUiState.Loading
            val accumulated = StringBuilder()
            try {
                withTimeout(TIMEOUT_MILLIS) {
                    model.generateContentStream(fullPrompt).collect { chunk ->
                        val textPart = chunk.text.orEmpty()
                        accumulated.append(textPart)
                        _uiState.value = CopilotUiState.Streaming(accumulated.toString())
                    }
                }
                val finalOutput = accumulated.toString().trim()
                if (finalOutput.isNotEmpty()) {
                    _uiState.value = CopilotUiState.Success(finalOutput)
                } else {
                    _uiState.value = CopilotUiState.Error("O Copiloto IA não retornou resposta.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Copilot AI request timed out", e)
                _uiState.value = CopilotUiState.Error(
                    "Tempo limite de 60 segundos atingido ao consultar o Copiloto IA. Tente novamente.",
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI generation failed", e)
                _uiState.value = CopilotUiState.Error(
                    e.localizedMessage ?: "Falha ao consultar o Copiloto IA.",
                )
            }
        }
    }

    fun resetState() {
        _uiState.value = CopilotUiState.Idle
    }

    private companion object {
        const val TAG = "CopilotAiVM"
        const val TIMEOUT_MILLIS = 60_000L
    }
}
