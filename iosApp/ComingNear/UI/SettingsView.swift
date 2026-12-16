import Shared
import SwiftUI

struct SettingsView: View {
    @Environment(\.dismiss) private var dismiss
    @EnvironmentObject private var viewModel: AppViewModel

    @State private var botToken: String = ""
    @State private var chatId: String = ""
    @State private var notificationMessage: String = AppPreferences.companion.DEFAULT_NOTIFICATION_MESSAGE
    @State private var cooldownMinutes: String = String(AppPreferences.companion.DEFAULT_COOLDOWN_MINUTES)

    @State private var isTesting = false
    @State private var testStatusMessage: String?
    @State private var testSucceeded = false

    var body: some View {
        Form {
            Section("Telegram Bot") {
                SecureField("Bot Token", text: $botToken)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                TextField("Chat ID", text: $chatId)
                    .keyboardType(.numbersAndPunctuation)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
            }

            Section("Notification") {
                TextField("Arrival Message", text: $notificationMessage)
                HStack {
                    Text("Cooldown (minutes)")
                    Spacer()
                    TextField("30", text: $cooldownMinutes)
                        .keyboardType(.numberPad)
                        .multilineTextAlignment(.trailing)
                        .frame(width: 80)
                }
                Text("Allowed range: 1 to 1,440 minutes (24 hours).")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }

            Section {
                Button {
                    Task {
                        await runTestTelegram()
                    }
                } label: {
                    HStack {
                        if isTesting {
                            ProgressView()
                                .padding(.trailing, 4)
                        }
                        Text("Test Telegram")
                    }
                }
                .disabled(isTesting)

                if let testStatusMessage {
                    Text(testStatusMessage)
                        .font(.footnote)
                        .foregroundStyle(testSucceeded ? .green : .red)
                }
            }
        }
        .navigationTitle("Telegram Settings")
        .toolbar {
            ToolbarItem(placement: .confirmationAction) {
                Button("Save") {
                    Task {
                        let parsedCooldown = Int64(cooldownMinutes) ?? AppPreferences.companion.DEFAULT_COOLDOWN_MINUTES
                        await viewModel.saveTelegramSettings(
                            botToken: botToken,
                            chatId: chatId,
                            notificationMessage: notificationMessage,
                            cooldownMinutes: parsedCooldown
                        )
                        dismiss()
                    }
                }
            }
        }
        .onAppear {
            botToken = viewModel.botToken
            chatId = viewModel.chatId
            notificationMessage = viewModel.notificationMessage
            cooldownMinutes = String(viewModel.cooldownMinutes)
        }
    }

    private func runTestTelegram() async {
        isTesting = true
        testStatusMessage = nil
        let result = await viewModel.testTelegram(
            botToken: botToken,
            chatId: chatId,
            message: notificationMessage
        )
        isTesting = false
        testSucceeded = result.success
        if result.success {
            testStatusMessage = "Message sent successfully!"
        } else {
            testStatusMessage = result.errorMessage ?? "Failed to send Telegram message."
        }
    }
}
