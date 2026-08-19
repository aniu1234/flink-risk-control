import React from 'react';
import ReactDOM from 'react-dom/client';
import { ConfigProvider } from 'antd';
import { QueryClientProvider } from '@tanstack/react-query';
import zhCN from 'antd/locale/zh_CN';
import RootApp from './app/RootApp';
import { queryClient } from './api/query';
import './index.css';
import './styles/modules.css';
import './styles/command.css';

ReactDOM.createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <QueryClientProvider client={queryClient}>
      <ConfigProvider
        locale={zhCN}
        theme={{
          token: {
            colorPrimary: '#d96f2d',
            colorInfo: '#476e60',
            colorSuccess: '#66885f',
            colorWarning: '#d69a37',
            colorError: '#b8493d',
            borderRadius: 10,
            borderRadiusLG: 18,
            fontFamily: "'Manrope', sans-serif",
            colorBgContainer: '#fffdf8',
            colorBgElevated: '#fffdf8',
            colorBorderSecondary: 'rgba(20,25,24,.1)',
            colorText: '#202623',
            colorTextSecondary: '#69706c',
          },
          components: {
            Card: { colorBgContainer: '#fffdf8', borderRadiusLG: 18 },
            Table: { headerBg: '#f2eee6', headerColor: '#525955' },
          },
        }}
      >
        <RootApp />
      </ConfigProvider>
    </QueryClientProvider>
  </React.StrictMode>,
);
