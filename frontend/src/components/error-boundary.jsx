import { Component } from 'react';
import { AlertTriangle, Home, RefreshCw } from 'lucide-react';
import { Button } from './ui';

export class ErrorBoundary extends Component {
  constructor(props) {
    super(props);
    this.state = { hasError: false, message: '' };
  }

  static getDerivedStateFromError(error) {
    return {
      hasError: true,
      message: error?.message || 'Đã xảy ra lỗi hiển thị không mong muốn.',
    };
  }

  componentDidCatch(error, errorInfo) {
    if (typeof console !== 'undefined' && console.error) {
      console.error('HomeHub UI ErrorBoundary caught error:', error, errorInfo);
    }
  }

  handleReload = () => {
    this.setState({ hasError: false, message: '' });
    if (typeof window !== 'undefined') {
      window.location.reload();
    }
  };

  handleGoHome = () => {
    this.setState({ hasError: false, message: '' });
    if (typeof window !== 'undefined') {
      window.location.assign('/');
    }
  };

  render() {
    if (this.state.hasError) {
      return (
        <div className="min-h-screen flex items-center justify-center bg-ocean-surface p-4">
          <div className="w-full max-w-md rounded-2xl border border-ocean-border/20 bg-white p-6 text-center shadow-lg space-y-4">
            <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-full bg-red-50 text-semantic-danger">
              <AlertTriangle className="h-6 w-6" />
            </div>
            <div className="space-y-1.5">
              <h1 className="text-base font-semibold text-ocean-text">
                Ứng dụng gặp sự cố hiển thị
              </h1>
              <p className="text-sm text-ocean-text/70">
                Vui lòng tải lại trang hoặc quay về màn hình chính để tiếp tục sử dụng HomeHub.
              </p>
            </div>
            <div className="flex flex-wrap items-center justify-center gap-2.5 pt-1">
              <Button onClick={this.handleReload}>
                <RefreshCw className="h-4 w-4" /> Tải lại ứng dụng
              </Button>
              <Button variant="secondary" onClick={this.handleGoHome}>
                <Home className="h-4 w-4" /> Về trang chủ
              </Button>
            </div>
          </div>
        </div>
      );
    }
    return this.props.children;
  }
}
