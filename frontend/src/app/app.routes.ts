import { Routes } from '@angular/router';
import { logadoGuard, visitanteGuard } from './core/auth/auth.guard';
import { inicioGuard } from './core/auth/inicio.guard';

/**
 * Todas as telas do app. Cada uma só é baixada quando a pessoa abre (loadComponent),
 * o que deixa a primeira abertura mais rápida no celular.
 */
export const routes: Routes = [
  {
    path: 'entrar',
    canActivate: [visitanteGuard],
    title: 'Entrar',
    loadComponent: () => import('./auth/entrar.component').then((m) => m.EntrarComponent),
  },
  {
    path: 'cadastro',
    canActivate: [visitanteGuard],
    title: 'Criar conta',
    loadComponent: () => import('./auth/cadastro.component').then((m) => m.CadastroComponent),
  },
  {
    path: 'esqueci-senha',
    canActivate: [visitanteGuard],
    title: 'Esqueci minha senha',
    loadComponent: () => import('./auth/esqueci-senha.component').then((m) => m.EsqueciSenhaComponent),
  },
  {
    // Sem guarda: o link do e-mail funciona mesmo com alguém logado neste aparelho.
    path: 'redefinir-senha',
    title: 'Senha nova',
    loadComponent: () => import('./auth/redefinir-senha.component').then((m) => m.RedefinirSenhaComponent),
  },
  {
    // Sem o menu lateral: só a próxima dose, para quem toma os próprios remédios.
    path: 'tela-grande',
    canActivate: [logadoGuard],
    title: 'Meus remédios',
    loadComponent: () => import('./dose/tela-grande.component').then((m) => m.TelaGrandeComponent),
  },
  {
    path: '',
    canActivate: [logadoGuard],
    loadComponent: () => import('./layout/casca.component').then((m) => m.CascaComponent),
    children: [
      {
        path: 'hoje',
        title: 'Hoje',
        loadComponent: () => import('./dose/hoje.component').then((m) => m.HojeComponent),
      },
      {
        path: 'pacientes',
        title: 'Pacientes',
        loadComponent: () => import('./paciente/pacientes.component').then((m) => m.PacientesComponent),
      },
      {
        path: 'pacientes/:id',
        title: 'Paciente',
        loadComponent: () =>
          import('./paciente/paciente-detalhe.component').then((m) => m.PacienteDetalheComponent),
      },
      {
        path: 'medicamentos/:id',
        title: 'Remédio',
        loadComponent: () =>
          import('./medicamento/medicamento-detalhe.component').then((m) => m.MedicamentoDetalheComponent),
      },
      {
        path: 'compras',
        title: 'Compras',
        loadComponent: () => import('./compras/compras.component').then((m) => m.ComprasComponent),
      },
      {
        path: 'convites',
        title: 'Convites',
        loadComponent: () => import('./vinculo/convites.component').then((m) => m.ConvitesComponent),
      },
      {
        path: 'conta',
        title: 'Minha conta',
        loadComponent: () => import('./conta/minha-conta.component').then((m) => m.MinhaContaComponent),
      },
      // A guarda sempre redireciona: tela grande ou Hoje.
      { path: '', pathMatch: 'full', canActivate: [inicioGuard], children: [] },
    ],
  },
  { path: '**', redirectTo: '' },
];
