package com.example.myexpenseapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.myexpenseapp.data.entity.AppUser
import com.example.myexpenseapp.data.entity.UserRole
import com.example.myexpenseapp.data.repository.ExpenseRepository
import com.example.myexpenseapp.ui.theme.ExpenseTheme

@Composable
fun LoginScreen(
    onLogin: (AppUser) -> Unit,
    modifier: Modifier = Modifier
) {
    ExpenseTheme {
        val isLoginModeState = remember { mutableStateOf<Boolean>(true) }
        val emailState = remember { mutableStateOf<String>("") }
        val passwordState = remember { mutableStateOf<String>("") }
        val nameState = remember { mutableStateOf<String>("") }

        val context = LocalContext.current
        val repo = ExpenseRepository.getInstance(context)

        val isLoginMode = isLoginModeState.value
        val email = emailState.value
        val password = passwordState.value
        val name = nameState.value

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "MyExpenseApp",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isLoginMode) "Welcome back" else "Create an account",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(32.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { emailState.value = it },
                label = { Text(text = "Email") },
                singleLine = true,
                modifier = Modifier.width(300.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { passwordState.value = it },
                label = { Text(text = "Password") },
                singleLine = true,
                modifier = Modifier.width(300.dp)
            )

            if (!isLoginMode) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { nameState.value = it },
                    label = { Text(text = "Full name") },
                    singleLine = true,
                    modifier = Modifier.width(300.dp)
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            val buttonEnabled = email.isNotBlank() && password.isNotBlank() && (isLoginMode || name.isNotBlank())
            val buttonText = if (isLoginMode) "Login" else "Sign up"

            Button(
                onClick = {
                    if (!buttonEnabled) return@Button
                    if (isLoginMode) {
                        val user = repo.validateLogin(email, password)
                        if (user != null) {
                            onLogin(user)
                        }
                    } else {
                        val existing = repo.getUserByEmail(email)
                        if (existing == null) {
                            repo.insertUser(
                                AppUser(
                                    email = email,
                                    password = password,
                                    name = name.ifBlank { "User" },
                                    role = UserRole.USER
                                )
                            )
                            val newUser = repo.getUserByEmail(email)!!
                            onLogin(newUser)
                        }
                    }
                },
                enabled = buttonEnabled,
                modifier = Modifier.width(300.dp).height(52.dp)
            ) {
                Text(text = buttonText)
            }

            Spacer(modifier = Modifier.height(16.dp))

            TextButton(onClick = { isLoginModeState.value = !isLoginMode }) {
                Text(
                    text = if (isLoginMode) "Don't have an account? Sign up" else "Already have an account? Login",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
