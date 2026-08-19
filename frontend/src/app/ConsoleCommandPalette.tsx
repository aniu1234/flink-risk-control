import { AppstoreOutlined, ArrowRightOutlined, SearchOutlined } from '@ant-design/icons';
import { Empty, Input, Modal, Tag, Typography } from 'antd';
import { useEffect, useMemo, useState } from 'react';
import type { ServerMenu } from '@/types/auth';
import { moduleGroup } from './menuCatalog';
const { Text } = Typography;

export function ConsoleCommandPalette({
  open,
  menus,
  onClose,
  onNavigate,
}: {
  open: boolean;
  menus: ServerMenu[];
  onClose: () => void;
  onNavigate: (path: string) => void;
}) {
  const [keyword, setKeyword] = useState('');
  useEffect(() => {
    if (!open) setKeyword('');
  }, [open]);
  const filtered = useMemo(() => {
    const normalized = keyword.trim().toLowerCase();
    if (!normalized) return menus;
    return menus.filter((item) =>
      `${item.label} ${item.key} ${item.requiredPermission}`.toLowerCase().includes(normalized),
    );
  }, [keyword, menus]);
  return (
    <Modal className="command-modal" open={open} onCancel={onClose} footer={null} closable={false} width={620}>
      <Input
        autoFocus
        allowClear
        value={keyword}
        onChange={(event) => setKeyword(event.target.value)}
        prefix={<SearchOutlined />}
        placeholder="搜索租户、凭证、策略或运营模块…"
      />
      <div className="command-results">
        {filtered.length === 0 ? (
          <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="没有匹配的可用模块" />
        ) : (
          filtered.map((item) => (
            <button key={item.key} onClick={() => onNavigate(item.path)}>
              <span>
                <AppstoreOutlined />
              </span>
              <div>
                <strong>{item.label}</strong>
                <Text type="secondary">
                  {moduleGroup(item.order)} · {item.requiredPermission}
                </Text>
              </div>
              <Tag>{String(item.order).padStart(3, '0')}</Tag>
              <ArrowRightOutlined />
            </button>
          ))
        )}
      </div>
      <footer>
        <span>
          <kbd>ESC</kbd> 关闭
        </span>
        <span>结果已按当前成员权限过滤</span>
      </footer>
    </Modal>
  );
}
