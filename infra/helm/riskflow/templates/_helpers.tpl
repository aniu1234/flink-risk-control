{{- define "riskflow.name" -}}
{{- default .Chart.Name .Values.nameOverride | trunc 63 | trimSuffix "-" }}
{{- end }}

{{- define "riskflow.fullname" -}}
{{- if .Values.fullnameOverride }}
{{- .Values.fullnameOverride | trunc 63 | trimSuffix "-" }}
{{- else }}
{{- printf "%s-%s" .Release.Name (include "riskflow.name" .) | trunc 63 | trimSuffix "-" }}
{{- end }}
{{- end }}

{{- define "riskflow.labels" -}}
helm.sh/chart: {{ printf "%s-%s" .Chart.Name .Chart.Version | replace "+" "_" }}
app.kubernetes.io/name: {{ include "riskflow.name" . }}
app.kubernetes.io/instance: {{ .Release.Name }}
app.kubernetes.io/version: {{ .Chart.AppVersion | quote }}
app.kubernetes.io/managed-by: {{ .Release.Service }}
{{- with .Values.global.commonLabels }}
{{ toYaml . }}
{{- end }}
{{- end }}

{{- define "riskflow.selectorLabels" -}}
app.kubernetes.io/name: {{ include "riskflow.name" .root }}
app.kubernetes.io/instance: {{ .root.Release.Name }}
app.kubernetes.io/component: {{ .component }}
{{- end }}

{{- define "riskflow.serviceAccountName" -}}
{{- if .Values.serviceAccount.create }}
{{- default (include "riskflow.fullname" .) .Values.serviceAccount.name }}
{{- else }}
{{- default "default" .Values.serviceAccount.name }}
{{- end }}
{{- end }}

{{- define "riskflow.runtimeSecretName" -}}
{{- if .Values.runtimeSecret.create }}
{{- printf "%s-runtime" (include "riskflow.fullname" .) }}
{{- else }}
{{- required "runtimeSecret.existingSecret is required when runtimeSecret.create=false" .Values.runtimeSecret.existingSecret }}
{{- end }}
{{- end }}

{{- define "riskflow.image" -}}
{{- $registry := .root.Values.global.imageRegistry -}}
{{- $repository := .service.image.repository -}}
{{- $tag := default .root.Chart.AppVersion .service.image.tag -}}
{{- if $registry -}}
{{- printf "%s/%s:%s" (trimSuffix "/" $registry) $repository $tag -}}
{{- else -}}
{{- printf "%s:%s" $repository $tag -}}
{{- end -}}
{{- end }}

