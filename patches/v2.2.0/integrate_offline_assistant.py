#!/usr/bin/env python3
"""Integra o assistente offline ao fluxo privado; idempotente."""
from pathlib import Path

source = Path("app/src/main/java/com/masterresponde/app/NotificationAccessService.java")
text = source.read_text(encoding="utf-8")
marker = "    private boolean isDuplicatePrivateMessage("
if "OfflineAssistantEngine.findReply(prefs, incoming)" not in text:
    pos = text.find(marker)
    if pos < 0:
        raise SystemExit("Ponto de integração não encontrado; build interrompido.")
    before = text[:pos]
    # O método handlePrivate termina imediatamente antes do método de deduplicação.
    insert = """        // Assistente local: executa somente após fluxos especiais e regras cadastradas.
        String offlineReply = OfflineAssistantEngine.findReply(prefs, incoming);
        if (offlineReply != null && !offlineReply.trim().isEmpty()) {
            sendSingleWithProtection(
                    notification,
                    notificationKey,
                    "offline_assistant",
                    incoming,
                    offlineReply
            );
            return;
        }
    }

"""
    # Insere antes do método seguinte, fechando o método handlePrivate.
    # Remove a chave final existente do método anterior para evitar duplicação.
    last_close = before.rfind("    }")
    if last_close < 0:
        raise SystemExit("Fechamento de handlePrivate não encontrado.")
    text = before[:last_close] + insert + text[pos:]
    source.write_text(text, encoding="utf-8")
