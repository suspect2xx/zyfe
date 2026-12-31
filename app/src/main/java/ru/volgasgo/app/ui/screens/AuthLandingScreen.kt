package ru.volgasgo.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.volgasgo.app.data.net.SgoApiClient

private enum class AuthStep {
    Choices,
    Credentials,
}

@Composable
fun AuthLandingScreen(
    isLoading: Boolean,
    authError: String?,
    schools: List<SgoApiClient.SchoolItem>,
    isSearchingSchools: Boolean,
    onSearchSchools: (String) -> Unit,
    onLoginWithCredentials: (SgoApiClient.SchoolItem, String, String) -> Unit,
    onOpenGosuslugi: () -> Unit,
    onClearError: () -> Unit,
) {
    val drawProgress = remember { Animatable(0f) }
    val dotScale = remember { Animatable(0f) }
    var showWordmark by remember { mutableStateOf(false) }
    var showChoices by remember { mutableStateOf(false) }
    var step by remember { mutableStateOf(AuthStep.Choices) }

    LaunchedEffect(Unit) {
        drawProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing),
        )
        dotScale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
        )
        delay(80)
        showWordmark = true
        delay(220)
        showChoices = true
    }

    val logoSize by animateDpAsState(
        targetValue = if (showChoices) 84.dp else 118.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "logoSize",
    )

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (showChoices) Arrangement.Center else Arrangement.Center,
        ) {
            ZyfeAnimatedLogo(
                drawProgress = drawProgress.value,
                dotScale = dotScale.value,
                modifier = Modifier.size(logoSize),
            )

            Spacer(Modifier.height(14.dp))

            AnimatedVisibility(
                visible = showWordmark,
                enter = fadeIn(tween(380)) + slideInVertically(
                    initialOffsetY = { it / 2 },
                    animationSpec = tween(420, easing = FastOutSlowInEasing),
                ),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "zyfe",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-1.0).sp,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "электронный дневник • sgo.volganet.ru",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(Modifier.height(36.dp))

            AnimatedVisibility(
                visible = showChoices,
                enter = fadeIn(tween(420)) + slideInVertically(
                    initialOffsetY = { it / 3 },
                    animationSpec = tween(480, easing = FastOutSlowInEasing),
                ),
            ) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val dir = if (targetState == AuthStep.Credentials) 1 else -1
                        (fadeIn(tween(260)) + slideInHorizontally(tween(300)) { dir * it / 4 }) togetherWith
                            (fadeOut(tween(180)) + slideOutHorizontally(tween(240)) { -dir * it / 4 })
                    },
                    label = "authStep",
                ) { activeStep ->
                    when (activeStep) {
                        AuthStep.Choices -> AuthChoicePanel(
                            onOpenGosuslugi = {
                                onClearError()
                                onOpenGosuslugi()
                            },
                            onOpenCredentials = {
                                onClearError()
                                step = AuthStep.Credentials
                            },
                        )

                        AuthStep.Credentials -> CredentialsPanel(
                            isLoading = isLoading,
                            authError = authError,
                            schools = schools,
                            isSearchingSchools = isSearchingSchools,
                            onSearchSchools = onSearchSchools,
                            onSubmit = onLoginWithCredentials,
                            onBack = {
                                onClearError()
                                step = AuthStep.Choices
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZyfeAnimatedLogo(
    drawProgress: Float,
    dotScale: Float,
    modifier: Modifier = Modifier,
) {
    val strokeColor = MaterialTheme.colorScheme.onBackground
    val accentColor = MaterialTheme.colorScheme.primary
    val bgColor = MaterialTheme.colorScheme.surfaceContainer

    val basePath = remember { Path() }
    val segmentPath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }
    var lastWidth by remember { mutableStateOf(0f) }
    var lastHeight by remember { mutableStateOf(0f) }

    Box(
        modifier = modifier
            .background(bgColor, RoundedCornerShape(26.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val scaleX = size.width / 108f
            val scaleY = size.height / 108f
            val avgScale = (scaleX + scaleY) * 0.5f

            if (size.width != lastWidth || size.height != lastHeight) {
                lastWidth = size.width
                lastHeight = size.height
                basePath.reset()
                basePath.moveTo(34f * scaleX, 36f * scaleY)
                basePath.lineTo(70f * scaleX, 36f * scaleY)
                basePath.lineTo(36f * scaleX, 72f * scaleY)
                basePath.lineTo(62f * scaleX, 72f * scaleY)
                pathMeasure.setPath(basePath, false)
            }

            segmentPath.reset()
            pathMeasure.getSegment(
                0f,
                pathMeasure.length * drawProgress.coerceIn(0f, 1f),
                segmentPath,
                true,
            )

            drawPath(
                path = segmentPath,
                color = strokeColor,
                style = Stroke(
                    width = 7.5f * avgScale,
                    cap = StrokeCap.Square,
                    join = StrokeJoin.Miter,
                ),
            )

            if (dotScale > 0.01f) {
                drawCircle(
                    color = accentColor,
                    radius = 4.6f * avgScale * dotScale,
                    center = Offset(73f * scaleX, 72f * scaleY),
                )
            }
        }
    }
}

@Composable
private fun AuthChoicePanel(
    onOpenGosuslugi: () -> Unit,
    onOpenCredentials: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Button(
            onClick = onOpenGosuslugi,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Войти через Госуслуги",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        OutlinedButton(
            onClick = onOpenCredentials,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Badge,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Школа, логин и пароль",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = "Сессия шифруется локально и обновляется в фоне",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CredentialsPanel(
    isLoading: Boolean,
    authError: String?,
    schools: List<SgoApiClient.SchoolItem>,
    isSearchingSchools: Boolean,
    onSearchSchools: (String) -> Unit,
    onSubmit: (SgoApiClient.SchoolItem, String, String) -> Unit,
    onBack: () -> Unit,
) {
    var schoolQuery by remember { mutableStateOf("") }
    var selectedSchool by remember { mutableStateOf<SgoApiClient.SchoolItem?>(null) }
    var login by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(schoolQuery) {
        val trimmed = schoolQuery.trim()
        if (selectedSchool != null && selectedSchool?.name == trimmed) return@LaunchedEffect
        if (trimmed.length >= 2) {
            delay(320)
            onSearchSchools(trimmed)
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, enabled = !isLoading) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Назад")
                }
                Text(
                    text = "Вход по паролю СГО",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            OutlinedTextField(
                value = schoolQuery,
                onValueChange = {
                    schoolQuery = it
                    if (selectedSchool != null && it != selectedSchool?.name) {
                        selectedSchool = null
                    }
                },
                label = { Text("Номер или название школы") },
                leadingIcon = { Icon(Icons.Outlined.School, contentDescription = null) },
                trailingIcon = {
                    if (isSearchingSchools) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            AnimatedVisibility(visible = selectedSchool == null && schools.isNotEmpty() && schoolQuery.trim().length >= 2) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        schools.take(5).forEachIndexed { idx, item ->
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedSchool = item
                                        schoolQuery = item.name
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                            if (idx < schools.take(5).lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = login,
                onValueChange = { login = it },
                label = { Text("Логин") },
                leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Пароль") },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = null,
                        )
                    }
                },
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            AnimatedVisibility(visible = !authError.isNullOrBlank()) {
                Text(
                    text = authError.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            val schoolReady = selectedSchool ?: schools.firstOrNull {
                schoolQuery.trim().isNotEmpty() && it.name.contains(schoolQuery.trim(), ignoreCase = true)
            }
            val canSubmit = !isLoading && schoolReady != null && login.isNotBlank() && password.isNotEmpty()

            Button(
                onClick = {
                    if (schoolReady != null) {
                        onSubmit(schoolReady, login.trim(), password)
                    }
                },
                enabled = canSubmit,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    Text(
                        text = "Войти",
                        modifier = Modifier.padding(vertical = 6.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
